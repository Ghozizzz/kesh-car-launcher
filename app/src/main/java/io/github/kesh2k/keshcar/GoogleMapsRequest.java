package io.github.kesh2k.keshcar;

import android.content.Context;
import android.content.pm.PackageManager;

import org.json.JSONObject;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Scanner;

import javax.net.ssl.HttpsURLConnection;

final class GoogleMapsRequest {
  static final class AccessDenied extends IOException {}

  @SuppressWarnings("deprecation")
  static JSONObject post(Context context, String endpoint, String fields, JSONObject payload) throws Exception {
    String pkg = context.getPackageName();
    PackageManager pm = context.getPackageManager();
    String key = pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
        .metaData.getString("com.google.android.geo.API_KEY");
    byte[] digest = MessageDigest.getInstance("SHA-1").digest(
        pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures[0].toByteArray());
    StringBuilder fingerprint = new StringBuilder();
    for (byte value : digest) fingerprint.append(String.format(Locale.ROOT, "%02X", value & 0xff));

    HttpsURLConnection connection = (HttpsURLConnection)
        new URL(endpoint).openConnection();
    try {
      connection.setRequestMethod("POST");
      connection.setInstanceFollowRedirects(false);
      connection.setConnectTimeout(10000);
      connection.setReadTimeout(10000);
      connection.setDoOutput(true);
      connection.setRequestProperty("Content-Type", "application/json");
      connection.setRequestProperty("X-Goog-Api-Key", key);
      connection.setRequestProperty("X-Android-Package", pkg);
      connection.setRequestProperty("X-Android-Cert", fingerprint.toString());
      connection.setRequestProperty("X-Goog-FieldMask",
          fields);
      try (java.io.OutputStream output = connection.getOutputStream()) {
        output.write(payload.toString().getBytes(StandardCharsets.UTF_8));
      }
      int status = connection.getResponseCode();
      if (status == 401 || status == 403) throw new AccessDenied();
      if (status != 200) throw new IOException("Google Maps Platform HTTP " + status);
      try (Scanner body = new Scanner(connection.getInputStream(), "UTF-8").useDelimiter("\\A")) {
        return new JSONObject(body.next());
      }
    } finally {
      connection.disconnect();
    }
  }
}
