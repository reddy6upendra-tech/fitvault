/**
 * FitVault Free Metrics & Feedback Collector (Google Apps Script)
 * 100% Free ($0/month) backend for:
 *   - Website APK Download Counter
 *   - Unique App Installs, Daily Active Users (DAU), & Event counts
 *   - Website + In-App Real User Feedback & Ratings
 *
 * SETUP:
 *   1. Go to https://sheets.new -> create a blank Google Sheet named "FitVault Metrics"
 *   2. Click Extensions -> Apps Script
 *   3. Paste this entire file and click Save
 *   4. Click Deploy -> New deployment -> Web app
 *      - Execute as: Me
 *      - Who has access: Anyone
 *   5. Copy the Web App URL ending in /exec
 */

function doGet(e) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var summary = ensureSheet_(ss, "Summary", ["Metric", "Value"]);
  var installs = ensureSheet_(ss, "UniqueInstalls", ["InstallId", "FirstSeen", "LastSeen", "AppVersion", "Device"]);
  var dau = ensureSheet_(ss, "DailyActive", ["DateKey_InstallId", "DateKey", "InstallId", "AppVersion"]);
  var feedback = ensureSheet_(ss, "Feedback", ["Timestamp", "Source", "Rating", "Category", "Message", "Contact", "AppVersion", "Device", "InstallId"]);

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

  syncOverviewTab_(ss, payload, fbRows);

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

  if (type === "download") {
    var summary = ensureSheet_(ss, "Summary", ["Metric", "Value"]);
    var next = Number(getMetric_(summary, "downloads") || 0) + 1;
    setMetric_(summary, "downloads", next);
    refreshOverview_(ss);
    return jsonOk_({ ok: true, downloads: next });
  }

  if (type === "feedback") {
    var feedback = ensureSheet_(ss, "Feedback", ["Timestamp", "Source", "Rating", "Category", "Message", "Contact", "AppVersion", "Device", "InstallId"]);
    feedback.appendRow([
      nowIso,
      String(body.source || "web"),
      Number(body.rating || 5),
      String(body.category || "General"),
      String(body.message || ""),
      String(body.contact || ""),
      String(body.appVersion || "web"),
      String(body.deviceModel || ""),
      String(body.installId || "")
    ]);
    refreshOverview_(ss);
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
    upsertInstall_(installs, installId, nowIso, appVersion, device);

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
    ["ATTIRE LIVE DASHBOARD", "Value", "Updated (UTC)", new Date().toISOString()],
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
      return;
    }
  }
  sheet.appendRow([installId, nowIso, nowIso, version, device]);
}

function jsonOk_(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
