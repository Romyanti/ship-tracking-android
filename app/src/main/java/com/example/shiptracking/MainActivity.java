package com.example.shiptracking;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.OnMapReadyCallback;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private LinearLayout root;
    private LinearLayout shipList;
    private EditText searchInput;
    private SwipeRefreshLayout swipeRefresh;
    private FrameLayout contentFrame;

    private Button listButton;
    private Button mapButton;

    // Kartu info yang muncul saat marker diklik
    private LinearLayout infoCard;
    private TextView infoName;
    private TextView infoId;
    private TextView infoCoord;
    private String infoShipIdentifier = "";

    private MapView mapView;
    private MapLibreMap mapLibreMap;

    private ArrayList<Ship> ships = new ArrayList<>();

    private boolean isLoadingShips = false;
    private boolean mapReady = false;
    private boolean mapScreenVisible = false;
    private String selectedShipId = "";

    private final int BLUE = Color.rgb(25, 85, 145);
    private final int DARK = Color.rgb(30, 41, 59);
    private final int LIGHT = Color.rgb(245, 247, 250);
    private final int GREEN = Color.rgb(22, 163, 74);
    private final int GRAY = Color.rgb(100, 116, 139);

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable roundedBg(int fill, int radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) {
            d.setStroke(dp(1), stroke);
        }
        return d;
    }

    private String relativeTime(String raw) {
        if (raw == null || raw.equals("-") || raw.isEmpty()) return "-";
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                long then = java.time.OffsetDateTime.parse(raw)
                        .toInstant().toEpochMilli();
                long diff = Math.max(0, System.currentTimeMillis() - then);
                long minutes = diff / 60000;
                if (minutes < 1) return "Just now";
                if (minutes < 60) return minutes + " min ago";
                long hours = minutes / 60;
                if (hours < 24) return hours + " hr ago";
                return (hours / 24) + " day ago";
            }
        } catch (Exception ignored) {
        }
        return raw;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        MapLibre.getInstance(getApplicationContext());

        String focus = getIntent().getStringExtra("focus_ship_id");
        selectedShipId = focus == null ? "" : focus.trim();

        createScreen(savedInstanceState);

        if (getIntent().getBooleanExtra("open_map", false)) {
            showMap();
        } else {
            showShipList();
        }

        loadShips();
    }

    private void createScreen(Bundle savedInstanceState) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(LIGHT);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        TextView title = new TextView(this);
        title.setText("SHIP TRACKING");
        title.setTextSize(22);
        title.setTextColor(Color.WHITE);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(dp(18), dp(16), dp(18), dp(16));
        title.setBackgroundColor(BLUE);
        root.addView(title);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(12), dp(10), dp(12), dp(6));

        listButton = new Button(this);
        listButton.setText("Ship List");
        listButton.setAllCaps(false);

        mapButton = new Button(this);
        mapButton.setText("Map");
        mapButton.setAllCaps(false);

        LinearLayout.LayoutParams tabLeft = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tabLeft.setMargins(0, 0, dp(6), 0);

        LinearLayout.LayoutParams tabRight = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tabRight.setMargins(dp(6), 0, 0, 0);

        tabs.addView(listButton, tabLeft);
        tabs.addView(mapButton, tabRight);
        root.addView(tabs);

        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setHint("Search vessel name or MMSI");
        searchInput.setTextColor(DARK);
        searchInput.setHintTextColor(GRAY);
        searchInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        searchInput.setBackground(roundedBg(Color.WHITE, 10,
                Color.rgb(203, 213, 225)));

        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        searchParams.setMargins(dp(12), dp(4), dp(12), dp(8));
        root.addView(searchInput, searchParams);

        contentFrame = new FrameLayout(this);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        root.addView(contentFrame, contentParams);

        swipeRefresh = new SwipeRefreshLayout(this);
        swipeRefresh.setColorSchemeColors(BLUE);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);

        shipList = new LinearLayout(this);
        shipList.setOrientation(LinearLayout.VERTICAL);
        shipList.setPadding(dp(12), dp(8), dp(12), dp(16));

        scrollView.addView(shipList);
        swipeRefresh.addView(scrollView);
        contentFrame.addView(swipeRefresh);

        mapView = new MapView(this);
        mapView.onCreate(savedInstanceState);
        mapView.setVisibility(View.INVISIBLE);
        contentFrame.addView(mapView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        mapView.addOnDidFailLoadingMapListener(errorMessage ->
                Toast.makeText(
                        MainActivity.this,
                        "Map error: " + errorMessage,
                        Toast.LENGTH_LONG
                ).show()
        );

        buildInfoCard();

        mapView.getMapAsync(new OnMapReadyCallback() {
            @Override
            public void onMapReady(MapLibreMap map) {
                mapLibreMap = map;

                String key = BuildConfig.MAPTILER_API_KEY;
                if (key == null || key.trim().isEmpty()) {
                    Toast.makeText(
                            MainActivity.this,
                            "MAPTILER_API_KEY belum diatur.",
                            Toast.LENGTH_LONG
                    ).show();
                    return;
                }

                map.moveCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(-2.5, 118.0), 4));

                String styleUrl =
                        "https://api.maptiler.com/maps/streets-v2/style.json?key="
                                + key.trim();

                map.setStyle(styleUrl, style -> {
                    mapReady = true;
                    mapView.post(() -> updateMapMarkers());
                });

                map.setOnMarkerClickListener(marker -> {
                    String identifier = marker.getSnippet();
                    Ship found = findShipByIdentifier(identifier);
                    if (found != null) {
                        showInfoCard(found);
                        if (found.hasValidCoordinate()) {
                            map.animateCamera(CameraUpdateFactory.newLatLng(
                                    new LatLng(found.latitude, found.longitude)));
                        }
                    }
                    return true;
                });

                map.addOnMapClickListener(point -> {
                    hideInfoCard();
                    return false;
                });
            }
        });

        swipeRefresh.setOnRefreshListener(() -> {
            if (!isLoadingShips) {
                loadShips();
            } else {
                swipeRefresh.setRefreshing(false);
            }
        });

        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {
                if (!isLoadingShips || !ships.isEmpty()) {
                    renderShipList(s.toString());
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        listButton.setOnClickListener(v -> showShipList());
        mapButton.setOnClickListener(v -> showMap());

        setContentView(root);
    }

    private void buildInfoCard() {
        infoCard = new LinearLayout(this);
        infoCard.setOrientation(LinearLayout.VERTICAL);
        infoCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        infoCard.setBackground(roundedBg(Color.WHITE, 14, 0));
        infoCard.setElevation(dp(8));
        infoCard.setVisibility(View.GONE);

        infoName = new TextView(this);
        infoName.setTextSize(18);
        infoName.setTextColor(DARK);
        infoName.setTypeface(null, Typeface.BOLD);

        infoId = new TextView(this);
        infoId.setTextSize(14);
        infoId.setTextColor(GRAY);

        infoCoord = new TextView(this);
        infoCoord.setTextSize(14);
        infoCoord.setTextColor(DARK);

        Button detailButton = new Button(this);
        detailButton.setText("View Detail");
        detailButton.setAllCaps(false);
        detailButton.setTextColor(Color.WHITE);
        detailButton.setBackground(roundedBg(BLUE, 10, 0));
        detailButton.setOnClickListener(v -> {
            if (!infoShipIdentifier.isEmpty()) {
                Intent intent = new Intent(
                        MainActivity.this, ShipDetailActivity.class);
                intent.putExtra("ship_id", infoShipIdentifier);
                startActivity(intent);
            } else {
                Toast.makeText(
                        MainActivity.this,
                        "Identifier kapal tidak tersedia.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        infoCard.addView(infoName);
        infoCard.addView(infoId);
        infoCard.addView(infoCoord);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(0, dp(10), 0, 0);
        infoCard.addView(detailButton, btnParams);

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        cardParams.gravity = Gravity.BOTTOM;
        cardParams.setMargins(dp(12), dp(12), dp(12), dp(16));
        contentFrame.addView(infoCard, cardParams);
    }

    private void showInfoCard(Ship ship) {
        infoShipIdentifier = ship.getIdentifier();
        infoName.setText(ship.name);
        infoId.setText(ship.getIdentifierLabel());
        infoCoord.setText(String.format(
                Locale.US, "Lat: %.5f   Lng: %.5f",
                ship.latitude, ship.longitude));
        infoCard.setVisibility(View.VISIBLE);
    }

    private void hideInfoCard() {
        infoCard.setVisibility(View.GONE);
        infoShipIdentifier = "";
    }

    private Ship findShipByIdentifier(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) return null;
        String target = identifier.trim();
        for (Ship ship : ships) {
            if (target.equals(ship.getIdentifier())) {
                return ship;
            }
        }
        return null;
    }

    private void setActiveTab(boolean mapActive) {
        styleTab(listButton, !mapActive);
        styleTab(mapButton, mapActive);
    }

    private void styleTab(Button button, boolean active) {
        if (active) {
            button.setBackground(roundedBg(BLUE, 10, 0));
            button.setTextColor(Color.WHITE);
        } else {
            button.setBackground(roundedBg(Color.WHITE, 10, BLUE));
            button.setTextColor(BLUE);
        }
    }

    private void showShipList() {
        mapScreenVisible = false;
        setActiveTab(false);
        hideInfoCard();
        searchInput.setVisibility(View.VISIBLE);
        swipeRefresh.setVisibility(View.VISIBLE);
        mapView.setVisibility(View.INVISIBLE);
    }

    private void showMap() {
        mapScreenVisible = true;
        setActiveTab(true);
        searchInput.setVisibility(View.GONE);
        swipeRefresh.setVisibility(View.GONE);
        mapView.setVisibility(View.VISIBLE);

        mapView.post(() -> {
            if (mapReady) {
                updateMapMarkers();
            }
        });
    }

    private void loadShips() {
        isLoadingShips = true;
        swipeRefresh.post(() -> swipeRefresh.setRefreshing(true));

        if (ships.isEmpty()) {
            showLoadingState();
        }

        ShipApiService.fetchShips(new ShipApiService.ShipsCallback() {
            @Override
            public void onSuccess(ArrayList<Ship> result) {
                if (isFinishing() || isDestroyed()) return;

                isLoadingShips = false;
                ships = result != null ? result : new ArrayList<>();
                swipeRefresh.setRefreshing(false);

                renderShipList(searchInput.getText().toString());

                if (mapReady) {
                    updateMapMarkers();
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;

                isLoadingShips = false;
                swipeRefresh.setRefreshing(false);

                if (ships.isEmpty()) {
                    showListMessage(
                            "Unable to load ship data.\n\n" + message, true);
                } else {
                    Toast.makeText(
                            MainActivity.this,
                            "Refresh gagal: " + message,
                            Toast.LENGTH_LONG
                    ).show();
                }
            }
        });
    }

    private void showLoadingState() {
        shipList.removeAllViews();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(16), dp(48), dp(16), dp(24));

        ProgressBar spinner = new ProgressBar(this);
        box.addView(spinner);

        TextView label = new TextView(this);
        label.setText("Loading ship positions...");
        label.setTextSize(14);
        label.setTextColor(GRAY);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(12), 0, 0);
        box.addView(label, lp);

        shipList.addView(box, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void renderShipList(String keyword) {
        shipList.removeAllViews();

        if (ships.isEmpty()) {
            showListMessage("No ship data available.", true);
            return;
        }

        String query = keyword.trim().toLowerCase(Locale.ROOT);
        int shown = 0;

        for (Ship ship : ships) {
            String searchable = (
                    ship.name + " " +
                            ship.getIdentifier() + " " +
                            ship.imo + " " +
                            ship.mmsi
            ).toLowerCase(Locale.ROOT);

            if (!query.isEmpty() && !searchable.contains(query)) {
                continue;
            }

            shown++;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(roundedBg(Color.WHITE, 14,
                    Color.rgb(226, 232, 240)));

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.setMargins(0, 0, 0, dp(12));

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = new TextView(this);
            name.setText(ship.name);
            name.setTextSize(17);
            name.setTextColor(DARK);
            name.setTypeface(null, Typeface.BOLD);

            boolean moving = ship.speed > 0.5;
            TextView badge = new TextView(this);
            badge.setText(moving ? "Moving" : "Stopped");
            badge.setTextSize(12);
            badge.setTextColor(Color.WHITE);
            badge.setPadding(dp(10), dp(3), dp(10), dp(3));
            badge.setBackground(roundedBg(moving ? GREEN : GRAY, 20, 0));

            topRow.addView(name, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            topRow.addView(badge);

            TextView identifier = new TextView(this);
            identifier.setText(ship.getIdentifierLabel());
            identifier.setTextSize(13);
            identifier.setTextColor(GRAY);

            TextView position = new TextView(this);
            position.setText(String.format(
                    Locale.US,
                    "Lat: %.5f    Lng: %.5f",
                    ship.latitude, ship.longitude));
            position.setTextSize(13);
            position.setTextColor(DARK);
            position.setPadding(0, dp(6), 0, 0);

            TextView movement = new TextView(this);
            movement.setText(String.format(
                    Locale.US,
                    "Speed: %.1f knots    Heading: %.0f°",
                    ship.speed, ship.heading));
            movement.setTextSize(13);
            movement.setTextColor(DARK);

            TextView updated = new TextView(this);
            updated.setText("Updated: " + relativeTime(ship.updatedAt));
            updated.setTextSize(12);
            updated.setTextColor(GRAY);
            updated.setPadding(0, dp(4), 0, 0);

            card.addView(topRow);
            card.addView(identifier);
            card.addView(position);
            card.addView(movement);
            card.addView(updated);

            card.setOnClickListener(v -> openDetail(ship));

            shipList.addView(card, cardParams);
        }

        if (shown == 0) {
            showListMessage("No ships match your search.", false);
        }
    }

    private void showListMessage(String message, boolean showRetry) {
        shipList.removeAllViews();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(16), dp(40), dp(16), dp(24));

        TextView text = new TextView(this);
        text.setText(message);
        text.setTextSize(15);
        text.setTextColor(DARK);
        text.setGravity(Gravity.CENTER);
        box.addView(text);

        if (showRetry) {
            Button retry = new Button(this);
            retry.setText("Try Again");
            retry.setAllCaps(false);
            retry.setOnClickListener(v -> {
                if (!isLoadingShips) {
                    loadShips();
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, dp(16), 0, 0);
            box.addView(retry, p);
        }

        shipList.addView(box, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void openDetail(Ship ship) {
        String id = ship.getIdentifier();
        if (id.isEmpty()) {
            Toast.makeText(
                    this,
                    "Identifier kapal tidak tersedia untuk membuka detail.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(this, ShipDetailActivity.class);
        intent.putExtra("ship_id", id);
        startActivity(intent);
    }

    private void updateMapMarkers() {
        if (!mapReady || mapLibreMap == null) {
            return;
        }

        mapLibreMap.clear();
        hideInfoCard();

        if (ships.isEmpty()) {
            return;
        }

        LatLngBounds.Builder boundsBuilder = new LatLngBounds.Builder();
        int validPositions = 0;
        Ship lastValid = null;

        for (Ship ship : ships) {
            if (!ship.hasValidCoordinate()) {
                continue;
            }

            LatLng position = new LatLng(ship.latitude, ship.longitude);

            mapLibreMap.addMarker(
                    new MarkerOptions()
                            .position(position)
                            .title(ship.name)
                            .snippet(ship.getIdentifier())
            );

            boundsBuilder.include(position);
            validPositions++;
            lastValid = ship;
        }

        if (!selectedShipId.isEmpty()) {
            Ship target = findShipByIdentifier(selectedShipId);
            if (target != null && target.hasValidCoordinate()) {
                mapLibreMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                                new LatLng(target.latitude, target.longitude),
                                8));
                showInfoCard(target);
                selectedShipId = "";
                return;
            }
        }

        if (validPositions == 1 && lastValid != null) {
            mapLibreMap.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                            new LatLng(lastValid.latitude, lastValid.longitude),
                            6));
        } else if (validPositions > 1) {
            try {
                LatLngBounds bounds = boundsBuilder.build();
                mapLibreMap.animateCamera(
                        CameraUpdateFactory.newLatLngBounds(bounds, dp(60)));
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        String focus = intent.getStringExtra("focus_ship_id");
        if (focus != null && !focus.trim().isEmpty()) {
            selectedShipId = focus.trim();
        }

        if (intent.getBooleanExtra("open_map", false)) {
            showMap();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mapView != null) mapView.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (mapView != null) mapView.onStop();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) {
            mapView.onSaveInstanceState(outState);
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }

    @Override
    protected void onDestroy() {
        if (mapView != null) {
            mapView.onDestroy();
        }
        super.onDestroy();
    }
}