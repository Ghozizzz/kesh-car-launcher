package io.github.kesh2k.keshcar;

import android.content.Context;
import android.location.Location;

import com.google.android.gms.maps.model.LatLng;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class DrivingRoute {
  final List<LatLng> points;
  final int meters;
  final double seconds;

  private DrivingRoute(List<LatLng> points, int meters, double seconds) {
    this.points = points;
    this.meters = meters;
    this.seconds = seconds;
  }

  static DrivingRoute fetch(Context context, Location origin, String destination, String placeId) throws Exception {
    JSONObject coordinates = new JSONObject().put("latitude", origin.getLatitude())
        .put("longitude", origin.getLongitude());
    JSONObject payload = new JSONObject()
        .put("origin", new JSONObject().put("location", new JSONObject().put("latLng", coordinates)))
        .put("destination", new JSONObject().put(placeId == null ? "address" : "placeId", placeId == null ? destination : placeId))
        .put("travelMode", "DRIVE")
        .put("polylineEncoding", "GEO_JSON_LINESTRING")
        .put("languageCode", Locale.getDefault().toLanguageTag());

    JSONObject response = GoogleMapsRequest.post(context, "https://routes.googleapis.com/directions/v2:computeRoutes",
        "routes.polyline.geoJsonLinestring,routes.distanceMeters,routes.duration", payload);
    JSONObject route = response.getJSONArray("routes").getJSONObject(0);
    JSONArray line = route.getJSONObject("polyline").getJSONObject("geoJsonLinestring")
        .getJSONArray("coordinates");
    List<LatLng> points = new ArrayList<>(line.length());
    for (int i = 0; i < line.length(); i++) {
      JSONArray point = line.getJSONArray(i);
      points.add(new LatLng(point.getDouble(1), point.getDouble(0)));
    }
    if (points.size() < 2) throw new IOException("No route geometry");
    String duration = route.getString("duration");
    return new DrivingRoute(points, route.optInt("distanceMeters"),
        Double.parseDouble(duration.substring(0, duration.length() - 1)));
  }
}
