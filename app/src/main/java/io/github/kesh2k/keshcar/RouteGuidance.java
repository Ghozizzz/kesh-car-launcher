package io.github.kesh2k.keshcar;

import android.Manifest;
import android.content.pm.PackageManager;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.libraries.navigation.CustomControlPosition;
import com.google.android.libraries.navigation.NavigationApi;
import com.google.android.libraries.navigation.NavigationView;
import com.google.android.libraries.navigation.Navigator;
import com.google.android.libraries.navigation.Waypoint;

final class RouteGuidance {
  private final Home home;
  private NavigationView view;
  private Navigator navigator;
  private final Navigator.ArrivalListener arrival = event -> finish(R.string.guidance_arrived);
  private boolean resumed, started, pending, keepScreenOn;
  private int request;

  RouteGuidance(Home home) { this.home = home; }

  boolean showing() { return view != null; }
  boolean pending() { return pending; }

  void start(String label, String placeId, LatLng end) {
    if (!resumed || pending || showing()) return;
    if (home.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
      toast(R.string.guidance_precise_location);
      return;
    }
    if (!home.hasFix) {
      toast(R.string.destination_wait_gps);
      return;
    }
    Waypoint.Builder builder = Waypoint.builder().setTitle(label);
    try {
      if (placeId == null) builder.setLatLng(end.latitude, end.longitude);
      else builder.setPlaceIdString(placeId);
    } catch (Waypoint.UnsupportedPlaceIdException unsupported) {
      builder.setLatLng(end.latitude, end.longitude);
    }
    Waypoint waypoint = builder.build();
    int attempt = ++request;
    setPending(true);
    NavigationApi.getNavigator(home, new NavigationApi.NavigatorListener() {
      @Override public void onNavigatorReady(Navigator ready) {
        if (!isCurrent(attempt)) return;
        navigator = ready;
        ready.setTaskRemovedBehavior(Navigator.TaskRemovedBehavior.QUIT_SERVICE);
        ready.setDestination(waypoint).setOnResultListener(status -> {
          if (!isCurrent(attempt)) return;
          if (!resumed || status != Navigator.RouteStatus.OK) {
            finish(resumed ? R.string.guidance_route_failed : 0);
            return;
          }
          showGuidance();
        });
      }

      @Override public void onError(int errorCode) {
        if (!isCurrent(attempt)) return;
        int message = R.string.guidance_unavailable;
        if (errorCode == NavigationApi.ErrorCode.NOT_AUTHORIZED) message = R.string.guidance_not_authorized;
        if (errorCode == NavigationApi.ErrorCode.TERMS_NOT_ACCEPTED) message = R.string.guidance_terms_required;
        finish(message);
      }
    });
  }

  private boolean isCurrent(int attempt) { return pending && request == attempt && !home.isDestroyed(); }

  private void setPending(boolean value) {
    pending = value;
    home.updateStartGuidance();
  }

  private void showGuidance() {
    NavigationView navigation = new NavigationView(home);
    view = navigation;
    keepScreenOn = (home.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0;
    home.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    home.navigationCenter.addView(navigation, new FrameLayout.LayoutParams(-1, -1));
    navigation.onCreate(null);
    navigation.onStart();
    navigation.onResume();
    navigation.setNavigationUiEnabled(true);
    navigation.setSpeedometerEnabled(true);
    TextView stop = home.text(16, Home.TXT, "sans-serif-medium");
    stop.setText(R.string.guidance_end);
    stop.setGravity(Gravity.CENTER);
    stop.setMinHeight(home.dp(48));
    stop.setPadding(home.dp(20), 0, home.dp(20), 0);
    stop.setBackground(home.navigationCard());
    stop.setOnClickListener(v -> finish(0));
    home.press(stop);
    navigation.setCustomControl(stop, CustomControlPosition.BOTTOM_END_BELOW);
    navigation.getMapAsync(map -> {
      if (view != navigation) return;
      map.setTrafficEnabled(true);
      if (home.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
        map.setMyLocationEnabled(true);
      map.followMyLocation(GoogleMap.CameraPerspective.TILTED);
    });
    navigator.addArrivalListener(arrival);
    navigator.startGuidance();
    setPending(false);
    home.showPage(0);
  }

  void finish(int message) {
    if (!pending && view == null) return;
    request++;
    if (navigator != null) {
      if (view != null) navigator.removeArrivalListener(arrival);
      navigator.stopGuidance();
      navigator.clearDestinations();
      navigator = null;
    }
    if (view != null) {
      if (resumed) view.onPause();
      if (started) view.onStop();
      view.onDestroy();
      home.navigationCenter.removeView(view);
      view = null;
      if (!keepScreenOn) home.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      home.showPage(home.page);
    }
    setPending(false);
    if (message != 0) toast(message);
  }

  void updateVisibility(boolean dashboard) {
    if (view != null) view.setVisibility(dashboard ? android.view.View.GONE : android.view.View.VISIBLE);
  }

  void onStart() { started = true; if (view != null) view.onStart(); }
  void onResume() { resumed = true; if (view != null) view.onResume(); }
  void onPause() { resumed = false; if (view != null) view.onPause(); }
  void onStop() {
    started = false;
    if (view != null) view.onStop();
    if (pending) finish(0);
  }
  void onTrimMemory(int level) { if (view != null) view.onTrimMemory(level); }
  void onConfigurationChanged(android.content.res.Configuration configuration) {
    if (view != null) view.onConfigurationChanged(configuration);
  }

  private void toast(int message) { Toast.makeText(home, message, Toast.LENGTH_LONG).show(); }
}
