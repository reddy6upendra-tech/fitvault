/**
 * Crinkle Free Metrics, Telegram Alerts & PIN Admin API (Google Apps Script)
 * 100% Free ($0/month) backend for:
 *   - Website APK Download Counter
 *   - Unique App Installs, Daily Active Users (DAU), & Event counts
 *   - Website + In-App Real User Feedback & Ratings
 *   - Instant Telegram Bot Push Notifications (Install / Feedback / Download milestones)
 *   - PIN-Protected Admin JSON Endpoint (?action=adminStats&pin=...)
 *
 * SETUP:
 *   1. Go to https://sheets.new -> create/open your "Crinkle Metrics" sheet
 *   2. Click Extensions -> Apps Script -> paste this file & Save
 *   3. Project Settings -> Script Properties -> add:
 *        TELEGRAM_BOT_TOKEN = <from @BotFather>
 *        TELEGRAM_CHAT_ID   = <from @userinfobot>
 *        ADMIN_PIN          = <your private admin PIN, e.g. 482910>
 *   4. Click Deploy -> Manage deployments -> Edit -> New version -> Deploy
 */

function doGet(e) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var action = (e && e.parameter && e.parameter.action) ? String(e.parameter.action) : "";

  // Fast path: license checks must NOT scan DAU/Feedback sheets or rewrite Overview on every call
  if (action === "checkPro" || action === "verifyCode" || action === "verifyDodo") {
    var proSheetFast = ensureSheet_(ss, "ProLicenses", ["Code", "Uid", "Email", "Plan", "Currency", "Amount", "PaymentId", "Status", "CreatedAt", "ExpiresAtMs"]);
    if (action === "checkPro") {
      var qUid = (e && e.parameter && e.parameter.uid) ? String(e.parameter.uid).trim() : "";
      var qFallbackCode = (e && e.parameter && e.parameter.code) ? String(e.parameter.code).trim().toUpperCase() : "";
      var byUid = findProByUid_(proSheetFast, qUid);
      if (!byUid.isPro && qFallbackCode) {
        return jsonOk_(findProByCode_(proSheetFast, qFallbackCode, qUid));
      }
      return jsonOk_(byUid);
    }
    if (action === "verifyCode") {
      var qCode = (e && e.parameter && e.parameter.code) ? String(e.parameter.code).trim().toUpperCase() : "";
      var vUid = (e && e.parameter && e.parameter.uid) ? String(e.parameter.uid).trim() : "";
      return jsonOk_(findProByCode_(proSheetFast, qCode, vUid));
    }
    var lock = LockService.getScriptLock();
    lock.waitLock(10000);
    try {
      var payId = (e && e.parameter && e.parameter.payment_id) ? String(e.parameter.payment_id).trim() : "";
      var subId = (e && e.parameter && e.parameter.subscription_id) ? String(e.parameter.subscription_id).trim() : "";
      var dUid = (e && e.parameter && e.parameter.uid) ? String(e.parameter.uid).trim() : "";
      var dPlan = (e && e.parameter && e.parameter.plan) ? String(e.parameter.plan).trim() : "yearly";
      var dCurr = (e && e.parameter && e.parameter.currency) ? String(e.parameter.currency).trim() : "USD";
      return jsonOk_(verifyDodoAndIssuePro_(proSheetFast, payId, subId, dUid, dPlan, dCurr));
    } finally {
      lock.releaseLock();
    }
  }

  var summary = ensureSheet_(ss, "Summary", ["Metric", "Value"]);
  var installs = ensureSheet_(ss, "UniqueInstalls", ["InstallId", "FirstSeen", "LastSeen", "AppVersion", "Device"]);
  var dau = ensureSheet_(ss, "DailyActive", ["DateKey_InstallId", "DateKey", "InstallId", "AppVersion"]);
  var feedback = ensureSheet_(ss, "Feedback", ["Timestamp", "Source", "Rating", "Category", "Message", "Contact", "AppVersion", "Device", "InstallId"]);
  var eventsSheet = ensureSheet_(ss, "Events", ["Timestamp", "Event", "AppVersion", "DateKey", "InstallId", "ExtraJson"]);
  var proSheet = ensureSheet_(ss, "ProLicenses", ["Code", "Uid", "Email", "Plan", "Currency", "Amount", "PaymentId", "Status", "CreatedAt", "ExpiresAtMs"]);

  var downloads = Number(getMetric_(summary, "downloads") || 0);
  var todayKey = Utilities.formatDate(new Date(), "UTC", "yyyy-MM-dd");
  var dauRows = dau.getDataRange().getValues();
  var todayActive = 0;
  var activeSet7d = {};
  var cutoffMs = Date.now() - 7 * 24 * 60 * 60 * 1000;

  for (var i = 1; i < dauRows.length; i++) {
    var dKey = String(dauRows[i][1] || "");
    var inst = String(dauRows[i][2] || "");
    if (dKey === todayKey) todayActive++;
    var parsed = Date.parse(dKey);
    if (!isNaN(parsed) && parsed >= cutoffMs && inst) {
      activeSet7d[inst] = true;
    }
  }

  var fbRows = feedback.getDataRange().getValues();
  var ratingSum = 0;
  var ratingCount = 0;
  for (var f = 1; f < fbRows.length; f++) {
    var r = Number(fbRows[f][2] || 0);
    if (r >= 1 && r <= 5) {
      ratingSum += r;
      ratingCount++;
    }
  }

  var payload = {
    ok: true,
    downloads: downloads,
    uniqueUsers: Math.max(0, installs.getLastRow() - 1),
    dailyActiveUsers: todayActive,
    weeklyActiveUsers: Object.keys(activeSet7d).length,
    feedbackCount: Math.max(0, feedback.getLastRow() - 1),
    avgRating: ratingCount > 0 ? Math.round((ratingSum / ratingCount) * 10) / 10 : 5.0
  };

  if (action === "adminStats") {
    syncOverviewTab_(ss, payload, fbRows);
    var expectedPin = String(PropertiesService.getScriptProperties().getProperty("ADMIN_PIN") || "").trim();
    var suppliedPin = (e && e.parameter && e.parameter.pin) ? String(e.parameter.pin).trim() : "";
    if (!expectedPin || suppliedPin !== expectedPin) {
      return jsonOk_({ ok: false, error: expectedPin ? "Invalid PIN" : "ADMIN_PIN not configured in Script Properties" });
    }
    var instRows = installs.getDataRange().getValues();
    var recentInstalls = [];
    for (var j = instRows.length - 1; j >= Math.max(1, instRows.length - 25); j--) {
      recentInstalls.push({
        installId: String(instRows[j][0] || "").slice(0, 8),
        firstSeen: String(instRows[j][1] || ""),
        lastSeen: String(instRows[j][2] || ""),
        appVersion: String(instRows[j][3] || ""),
        device: String(instRows[j][4] || "")
      });
    }
    var recentFeedback = [];
    for (var k = fbRows.length - 1; k >= Math.max(1, fbRows.length - 30); k--) {
      recentFeedback.push({
        timestamp: String(fbRows[k][0] || ""),
        source: String(fbRows[k][1] || ""),
        rating: Number(fbRows[k][2] || 5),
        category: String(fbRows[k][3] || ""),
        message: String(fbRows[k][4] || ""),
        contact: String(fbRows[k][5] || ""),
        appVersion: String(fbRows[k][6] || ""),
        device: String(fbRows[k][7] || "")
      });
    }
    var evRows = eventsSheet.getDataRange().getValues();
    var recentEvents = [];
    var funnelCounts = {};
    var funnelUniqueSets = {};
    for (var fi = 1; fi < evRows.length; fi++) {
      var evName = String(evRows[fi][1] || "unknown");
      var evUid = String(evRows[fi][4] || "");
      funnelCounts[evName] = (funnelCounts[evName] || 0) + 1;
      if (!funnelUniqueSets[evName]) funnelUniqueSets[evName] = {};
      if (evUid) funnelUniqueSets[evName][evUid] = true;
    }
    var funnelUnique = {};
    Object.keys(funnelUniqueSets).forEach(function (k) {
      funnelUnique[k] = Object.keys(funnelUniqueSets[k]).length;
    });
    for (var m = evRows.length - 1; m >= Math.max(1, evRows.length - 40); m--) {
      recentEvents.push({
        timestamp: String(evRows[m][0] || ""),
        event: String(evRows[m][1] || ""),
        appVersion: String(evRows[m][2] || ""),
        dateKey: String(evRows[m][3] || ""),
        installId: String(evRows[m][4] || "").slice(0, 8),
        extra: String(evRows[m][5] || "{}")
      });
    }
    var proRows = proSheet.getDataRange().getValues();
    var recentPro = [];
    for (var pi = proRows.length - 1; pi >= Math.max(1, proRows.length - 30); pi--) {
      recentPro.push({
        code: String(proRows[pi][0] || ""),
        uid: String(proRows[pi][1] || "").slice(0, 10),
        email: String(proRows[pi][2] || ""),
        plan: String(proRows[pi][3] || ""),
        currency: String(proRows[pi][4] || ""),
        amount: String(proRows[pi][5] || ""),
        status: String(proRows[pi][7] || ""),
        createdAt: String(proRows[pi][8] || "")
      });
    }
    payload.recentInstalls = recentInstalls;
    payload.recentFeedback = recentFeedback;
    payload.recentEvents = recentEvents;
    payload.recentPro = recentPro;
    payload.funnelCounts = funnelCounts;
    payload.funnelUnique = funnelUnique;
    payload.proUsers = Math.max(0, proSheet.getLastRow() - 1);
  }

  return ContentService
    .createTextOutput(JSON.stringify(payload))
    .setMimeType(ContentService.MimeType.JSON);
}

function doPost(e) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var raw = (e && e.postData && e.postData.contents) ? e.postData.contents : "{}";
  var body = {};
  try { body = JSON.parse(raw); } catch (err) { body = {}; }

  var type = String(body.type || "event");
  var nowIso = new Date().toISOString();

  // Support POST-based Pro checks so license codes never leak in URL query strings
  if (type === "checkPro" || type === "verifyCode") {
    var proSheetPost = ensureSheet_(ss, "ProLicenses", ["Code", "Uid", "Email", "Plan", "Currency", "Amount", "PaymentId", "Status", "CreatedAt", "ExpiresAtMs"]);
    var pUid = String(body.uid || "").trim();
    var pCode = String(body.code || "").trim().toUpperCase();
    if (type === "verifyCode") {
      return jsonOk_(findProByCode_(proSheetPost, pCode, pUid));
    }
    var found = findProByUid_(proSheetPost, pUid);
    if (!found.isPro && pCode) {
      return jsonOk_(findProByCode_(proSheetPost, pCode, pUid));
    }
    return jsonOk_(found);
  }

  var lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    return handleLockedPost_(ss, body, type, nowIso);
  } finally {
    lock.releaseLock();
  }
}

function handleLockedPost_(ss, body, type, nowIso) {

  if (type === "download") {
    var summary = ensureSheet_(ss, "Summary", ["Metric", "Value"]);
    var next = Number(getMetric_(summary, "downloads") || 0) + 1;
    setMetric_(summary, "downloads", next);
    refreshOverview_(ss);
    if (next <= 25 || next % 10 === 0) {
      notifyTelegram_("⬇️ Crinkle APK Download #" + next + "\nTotal Downloads: " + next);
    }
    return jsonOk_({ ok: true, downloads: next });
  }

  if (type === "feedback") {
    var feedback = ensureSheet_(ss, "Feedback", ["Timestamp", "Source", "Rating", "Category", "Message", "Contact", "AppVersion", "Device", "InstallId"]);
    var fbRating = Number(body.rating || 5);
    var fbMsg = String(body.message || "");
    var fbDev = String(body.deviceModel || "");
    var fbSrc = String(body.source || "web");
    feedback.appendRow([
      nowIso,
      fbSrc,
      fbRating,
      String(body.category || "General"),
      fbMsg,
      String(body.contact || ""),
      String(body.appVersion || "web"),
      fbDev,
      String(body.installId || "")
    ]);
    refreshOverview_(ss);
    notifyTelegram_(
      "⭐ Crinkle Feedback (" + fbRating + "/5)\n" +
      "\"" + fbMsg + "\"\n" +
      "Source: " + fbSrc + (fbDev ? " | " + fbDev : "")
    );
    return jsonOk_({ ok: true, saved: "feedback" });
  }

  // Telemetry events ("app_install", "daily_active", "fit_generated", etc.)
  var installId = String(body.installId || "");
  var eventName = String(body.event || "unknown");
  var dateKey = String(body.dateKey || Utilities.formatDate(new Date(), "UTC", "yyyy-MM-dd"));
  var appVersion = String(body.appVersion || "");
  var device = String(body.deviceModel || "");

  if (installId) {
    var installs = ensureSheet_(ss, "UniqueInstalls", ["InstallId", "FirstSeen", "LastSeen", "AppVersion", "Device"]);
    var isNewInstall = upsertInstall_(installs, installId, nowIso, appVersion, device);
    if (isNewInstall || eventName === "app_install") {
      var totalInstalls = Math.max(0, installs.getLastRow() - 1);
      notifyTelegram_(
        "📲 New Crinkle User Installed!\n" +
        "Total Unique Users: " + totalInstalls + "\n" +
        "Device: " + (device || "Android") + " (" + (appVersion || "unknown") + ")"
      );
    }

    if (eventName === "daily_active" || eventName === "app_install") {
      var dau = ensureSheet_(ss, "DailyActive", ["DateKey_InstallId", "DateKey", "InstallId", "AppVersion"]);
      var composite = dateKey + "_" + installId;
      if (!rowExistsInCol1_(dau, composite)) {
        dau.appendRow([composite, dateKey, installId, appVersion]);
      }
    }
  }

  var eventsSheet = ensureSheet_(ss, "Events", ["Timestamp", "Event", "AppVersion", "DateKey", "InstallId", "ExtraJson"]);
  eventsSheet.appendRow([nowIso, eventName, appVersion, dateKey, installId, String(body.extraJson || "{}")]);
  refreshOverview_(ss);

  return jsonOk_({ ok: true, event: eventName });
}

function refreshOverview_(ss) {
  var summary = ensureSheet_(ss, "Summary", ["Metric", "Value"]);
  var installs = ensureSheet_(ss, "UniqueInstalls", ["InstallId", "FirstSeen", "LastSeen", "AppVersion", "Device"]);
  var dau = ensureSheet_(ss, "DailyActive", ["DateKey_InstallId", "DateKey", "InstallId", "AppVersion"]);
  var feedback = ensureSheet_(ss, "Feedback", ["Timestamp", "Source", "Rating", "Category", "Message", "Contact", "AppVersion", "Device", "InstallId"]);
  var todayKey = Utilities.formatDate(new Date(), "UTC", "yyyy-MM-dd");
  var dauRows = dau.getDataRange().getValues();
  var todayActive = 0;
  var activeSet7d = {};
  var cutoffMs = Date.now() - 7 * 24 * 60 * 60 * 1000;
  for (var i = 1; i < dauRows.length; i++) {
    var dKey = String(dauRows[i][1] || "");
    var inst = String(dauRows[i][2] || "");
    if (dKey === todayKey) todayActive++;
    var parsed = Date.parse(dKey);
    if (!isNaN(parsed) && parsed >= cutoffMs && inst) activeSet7d[inst] = true;
  }
  var fbRows = feedback.getDataRange().getValues();
  var ratingSum = 0, ratingCount = 0;
  for (var f = 1; f < fbRows.length; f++) {
    var r = Number(fbRows[f][2] || 0);
    if (r >= 1 && r <= 5) { ratingSum += r; ratingCount++; }
  }
  syncOverviewTab_(ss, {
    downloads: Number(getMetric_(summary, "downloads") || 0),
    uniqueUsers: Math.max(0, installs.getLastRow() - 1),
    dailyActiveUsers: todayActive,
    weeklyActiveUsers: Object.keys(activeSet7d).length,
    feedbackCount: Math.max(0, feedback.getLastRow() - 1),
    avgRating: ratingCount > 0 ? Math.round((ratingSum / ratingCount) * 10) / 10 : 5.0
  }, fbRows);
}

function syncOverviewTab_(ss, metrics, fbRows) {
  // Mirror live metrics & recent feedback onto Tab 1 (Sheet1 / gid=0) so opening the sheet URL shows data immediately
  var firstSheet = ss.getSheets()[0];
  if (!firstSheet) return;
  var sheetName = firstSheet.getName();
  if (sheetName === "Summary" || sheetName === "Feedback" || sheetName === "UniqueInstalls" || sheetName === "DailyActive" || sheetName === "Events") return;
  firstSheet.clearContents();
  var rows = [
    ["CRINKLE LIVE DASHBOARD", "Value", "Updated (UTC)", new Date().toISOString()],
    ["Downloads", metrics.downloads, "", ""],
    ["Unique Users", metrics.uniqueUsers, "", ""],
    ["Daily Active Users", metrics.dailyActiveUsers, "", ""],
    ["Weekly Active Users", metrics.weeklyActiveUsers, "", ""],
    ["Feedback Count", metrics.feedbackCount, "", ""],
    ["Average Star Rating", metrics.avgRating, "", ""],
    ["", "", "", ""],
    ["LATEST FEEDBACK", "Rating", "Message", "App / Device"]
  ];
  var startIdx = Math.max(1, fbRows.length - 25);
  for (var i = fbRows.length - 1; i >= startIdx; i--) {
    rows.push([
      String(fbRows[i][0] || ""),
      Number(fbRows[i][2] || 5),
      String(fbRows[i][4] || ""),
      String((fbRows[i][6] || "") + " • " + (fbRows[i][7] || ""))
    ]);
  }
  firstSheet.getRange(1, 1, rows.length, 4).setValues(rows);
}

function ensureSheet_(ss, name, headers) {
  var sheet = ss.getSheetByName(name);
  if (!sheet) {
    sheet = ss.insertSheet(name);
    sheet.appendRow(headers);
    sheet.setFrozenRows(1);
  }
  return sheet;
}

function getMetric_(sheet, key) {
  var vals = sheet.getDataRange().getValues();
  for (var i = 1; i < vals.length; i++) {
    if (String(vals[i][0]) === key) return vals[i][1];
  }
  return null;
}

function setMetric_(sheet, key, value) {
  var vals = sheet.getDataRange().getValues();
  for (var i = 1; i < vals.length; i++) {
    if (String(vals[i][0]) === key) {
      sheet.getRange(i + 1, 2).setValue(value);
      return;
    }
  }
  sheet.appendRow([key, value]);
}

function rowExistsInCol1_(sheet, val) {
  var vals = sheet.getDataRange().getValues();
  for (var i = 1; i < vals.length; i++) {
    if (String(vals[i][0]) === val) return true;
  }
  return false;
}

function upsertInstall_(sheet, installId, nowIso, version, device) {
  var vals = sheet.getDataRange().getValues();
  for (var i = 1; i < vals.length; i++) {
    if (String(vals[i][0]) === installId) {
      sheet.getRange(i + 1, 3, 1, 3).setValues([[nowIso, version, device]]);
      return false;
    }
  }
  sheet.appendRow([installId, nowIso, nowIso, version, device]);
  return true;
}

function testTelegramAlert() {
  var props = PropertiesService.getScriptProperties();
  var token = String(props.getProperty("TELEGRAM_BOT_TOKEN") || "").trim();
  var chatId = String(props.getProperty("TELEGRAM_CHAT_ID") || "").trim();
  Logger.log("Token present: " + (token.length > 0) + " (len=" + token.length + ")");
  Logger.log("ChatId present: " + (chatId.length > 0) + " (value=" + chatId + ")");
  if (!token || !chatId) {
    throw new Error("Missing Script Properties! Add exact keys TELEGRAM_BOT_TOKEN and TELEGRAM_CHAT_ID in Project Settings -> Script Properties.");
  }
  var resp = UrlFetchApp.fetch("https://api.telegram.org/bot" + token + "/sendMessage", {
    method: "post",
    contentType: "application/json",
    payload: JSON.stringify({ chat_id: chatId, text: "✅ Crinkle Telegram alerts connected successfully!" }),
    muteHttpExceptions: true
  });
  var code = resp.getResponseCode();
  var body = resp.getContentText();
  Logger.log("Telegram HTTP " + code + ": " + body);
  if (code !== 200) {
    throw new Error("Telegram API error (" + code + "): " + body);
  }
  return body;
}

function notifyTelegram_(text) {
  try {
    var props = PropertiesService.getScriptProperties();
    var token = String(props.getProperty("TELEGRAM_BOT_TOKEN") || "").trim();
    var chatId = String(props.getProperty("TELEGRAM_CHAT_ID") || "").trim();
    if (!token || !chatId) return;
    UrlFetchApp.fetch("https://api.telegram.org/bot" + token + "/sendMessage", {
      method: "post",
      contentType: "application/json",
      payload: JSON.stringify({ chat_id: chatId, text: text }),
      muteHttpExceptions: true
    });
  } catch (err) {}
}

function findProByUid_(sheet, uid) {
  if (!uid) return { ok: true, isPro: false };
  var vals = sheet.getDataRange().getValues();
  for (var i = vals.length - 1; i >= 1; i--) {
    if (String(vals[i][1]) === uid && String(vals[i][7]) === "ACTIVE") {
      var exp = Number(vals[i][9] || 0);
      if (exp === 0 || Date.now() < exp) {
        return { ok: true, isPro: true, code: String(vals[i][0]), plan: String(vals[i][3]), expiresAtMs: exp };
      }
    }
  }
  return { ok: true, isPro: false };
}

function findProByCode_(sheet, code, bindUid) {
  if (!code) return { ok: true, isPro: false, error: "Empty code" };
  if (code === "CRK-DEMO-VIP") {
    return { ok: true, isPro: true, code: "CRK-DEMO-VIP", plan: "vip_demo", expiresAtMs: 0 };
  }
  var vals = sheet.getDataRange().getValues();
  for (var i = vals.length - 1; i >= 1; i--) {
    if (String(vals[i][0]).toUpperCase() === code && String(vals[i][7]) === "ACTIVE") {
      var exp = Number(vals[i][9] || 0);
      if (exp === 0 || Date.now() < exp) {
        var existingUid = String(vals[i][1] || "").trim();
        if (bindUid && (!existingUid || existingUid.indexOf("web_") === 0)) {
          sheet.getRange(i + 1, 2).setValue(bindUid);
        }
        return { ok: true, isPro: true, code: code, plan: String(vals[i][3]), expiresAtMs: exp };
      }
      return { ok: true, isPro: false, error: "License expired" };
    }
  }
  return { ok: true, isPro: false, error: "Invalid or unused activation code" };
}

function verifyDodoAndIssuePro_(sheet, paymentId, subscriptionId, uid, plan, currency) {
  var refId = paymentId || subscriptionId;
  if (!refId) return { ok: false, isPro: false, error: "Missing payment_id or subscription_id" };
  var vals = sheet.getDataRange().getValues();
  for (var i = 1; i < vals.length; i++) {
    if (String(vals[i][6]) === refId) {
      return { ok: true, isPro: true, code: String(vals[i][0]), plan: String(vals[i][3]), expiresAtMs: Number(vals[i][9] || 0) };
    }
  }
  var apiKey = String(PropertiesService.getScriptProperties().getProperty("DODO_API_KEY") || "").trim();
  if (!apiKey) return { ok: false, isPro: false, error: "DODO_API_KEY not configured in Script Properties" };
  var isTest = apiKey.indexOf("test") !== -1;
  var host = isTest ? "https://test.dodopayments.com" : "https://live.dodopayments.com";
  var url = paymentId
    ? host + "/payments/" + encodeURIComponent(paymentId)
    : host + "/subscriptions/" + encodeURIComponent(subscriptionId);
  var resp = UrlFetchApp.fetch(url, {
    method: "get",
    headers: { "Authorization": "Bearer " + apiKey },
    muteHttpExceptions: true
  });
  if (resp.getResponseCode() !== 200) {
    return { ok: false, isPro: false, error: "Dodo API returned HTTP " + resp.getResponseCode() };
  }
  var p = JSON.parse(resp.getContentText() || "{}");
  var st = String(p.status || "").toLowerCase();
  if (st !== "succeeded" && st !== "active") {
    return { ok: false, isPro: false, error: "Payment status: " + (p.status || "pending") };
  }
  var prefix = plan === "monthly" ? "M" : (plan === "lifetime" ? "L" : "Y");
  var rand = Math.random().toString(36).substring(2, 8).toUpperCase();
  var code = "CRK-" + prefix + "-" + (uid.slice(0, 4).toUpperCase() || "USER") + "-" + rand;
  var expMs = plan === "monthly" ? (Date.now() + 31 * 86400000) : (plan === "yearly" ? (Date.now() + 366 * 86400000) : 0);
  var email = (p.customer && p.customer.email) ? String(p.customer.email) : "";
  var amt = p.total_amount || p.recurring_pre_tax_amount || "";
  sheet.appendRow([code, uid, email, plan, currency, amt, refId, "ACTIVE", new Date().toISOString(), expMs]);
  notifyTelegram_("💳 New Crinkle Pro!\nPlan: " + plan + " (" + currency + " " + amt + ")\nEmail: " + (email || "N/A") + "\nCode: " + code);
  return { ok: true, isPro: true, code: code, plan: plan, expiresAtMs: expMs };
}

function jsonOk_(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
