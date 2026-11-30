package io.github.kesh2k.keshcar;

import android.content.Context;
import android.location.Location;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class PlaceSuggestions {
  static final class Place {
    final String id;
    final String label;

    Place(String id, String label) {
      this.id = id;
      this.label = label;
    }

    @Override public String toString() { return label; }
  }

  static List<Place> search(Context context, String query, Location nearby) throws Exception {
    JSONObject payload = new JSONObject().put("input", query)
        .put("languageCode", Locale.getDefault().toLanguageTag());
    if (nearby != null) {
      JSONObject center = new JSONObject().put("latitude", nearby.getLatitude())
          .put("longitude", nearby.getLongitude());
      JSONObject circle = new JSONObject().put("center", center).put("radius", 15000);
      payload.put("locationBias", new JSONObject().put("circle", circle));
    }
    JSONObject response = GoogleMapsRequest.post(context, "https://places.googleapis.com/v1/places:autocomplete",
        "suggestions.placePrediction.placeId,suggestions.placePrediction.text.text", payload);
    List<Place> places = new ArrayList<>();
    JSONArray suggestions = response.optJSONArray("suggestions");
    if (suggestions == null) return places;
    for (int i = 0; i < suggestions.length(); i++) {
      JSONObject prediction = suggestions.getJSONObject(i).getJSONObject("placePrediction");
      places.add(new Place(prediction.getString("placeId"), prediction.getJSONObject("text").getString("text")));
    }
    return places;
  }
}
