/**
 * Google Apps Script Web App mail relay for Railway (bypasses blocked outbound SMTP ports).
 *
 * Setup:
 * 1. Go to https://script.google.com and create a new project.
 * 2. Paste this file into Code.gs.
 * 3. Project Settings -> Script Properties -> Add:
 *      Key:   MAIL_WEBHOOK_SECRET
 *      Value: <same random secret as Railway's MAIL_WEBHOOK_SECRET>
 * 4. Deploy -> New deployment -> Type: Web app
 *      Execute as: Me
 *      Who has access: Anyone
 * 5. Copy the Web App URL (https://script.google.com/macros/s/.../exec) into Railway's MAIL_WEBHOOK_URL.
 */
function doPost(e) {
  try {
    var payload = JSON.parse(e.postData.contents);
    var expectedSecret = PropertiesService.getScriptProperties().getProperty('MAIL_WEBHOOK_SECRET');

    if (!expectedSecret || payload.secret !== expectedSecret) {
      return ContentService.createTextOutput(JSON.stringify({ status: 'error', message: 'Unauthorized' }))
        .setMimeType(ContentService.MimeType.JSON);
    }

    if (!payload.to || !payload.subject || !payload.html) {
      return ContentService.createTextOutput(JSON.stringify({ status: 'error', message: 'Missing required fields' }))
        .setMimeType(ContentService.MimeType.JSON);
    }

    MailApp.sendEmail({
      to: payload.to,
      subject: payload.subject,
      htmlBody: payload.html,
      name: payload.senderName || 'WELO'
    });

    return ContentService.createTextOutput(JSON.stringify({ status: 'ok' }))
      .setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService.createTextOutput(JSON.stringify({ status: 'error', message: String(err) }))
      .setMimeType(ContentService.MimeType.JSON);
  }
}
