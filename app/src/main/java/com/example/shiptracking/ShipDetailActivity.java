package com.example.shiptracking;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.ArrayList;
import java.util.Locale;

public class ShipDetailActivity extends AppCompatActivity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final int BLUE = Color.rgb(25, 85, 145);
    private final int NAVY = Color.rgb(15, 38, 64);
    private final int DARK = Color.rgb(30, 41, 59);
    private final int GRAY = Color.rgb(100, 116, 139);
    private final int BG = Color.rgb(241, 245, 249);
    private final int LINE = Color.rgb(226, 232, 240);
    private final int GREEN = Color.rgb(22, 163, 74);
    private final int SOFT_BLUE = Color.rgb(224, 238, 252);

    private String identifier = "";
    private Ship baseShip;
    private Ship detailShip;
    private boolean detailLoading = false;
    private String detailError = null;

    private LinearLayout topContainer;
    private LinearLayout bottomContainer;

    private MapView miniMap;
    private MapLibreMap miniMapLibre;
    private boolean miniStyleReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        MapLibre.getInstance(getApplicationContext());

        String extra = getIntent().getStringExtra("ship_id");
        identifier = extra == null ? "" : extra.trim();

        createScreen(savedInstanceState);

        if (identifier.isEmpty()) {
            detailError = "Identifier kapal tidak ditemukan.";
            render();
            return;
        }

        loadBase();
        loadDetail();
    }

    private Ship current() {
        return detailShip != null ? detailShip : baseShip;
    }

    private void createScreen(Bundle savedInstanceState) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // Toolbar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.WHITE);
        bar.setPadding(dp(12), dp(12), dp(16), dp(12));

        TextView back = text("←", 24, DARK, true);
        back.setPadding(dp(8), dp(2), dp(16), dp(2));
        back.setOnClickListener(view -> finish());

        TextView title = text("Detail Kapal", 18, NAVY, true);

        bar.addView(back);
        bar.addView(title);
        root.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));

        View barLine = new View(this);
        barLine.setBackgroundColor(LINE);
        root.addView(barLine, new LinearLayout.LayoutParams(MATCH, dp(1)));

        // Isi yang bisa di-scroll
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(8));

        topContainer = new LinearLayout(this);
        topContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(topContainer, new LinearLayout.LayoutParams(MATCH, WRAP));

        // Peta mini
        FrameLayout mapFrame = new FrameLayout(this);
        mapFrame.setBackground(bg(Color.WHITE, 16, LINE));
        mapFrame.setPadding(dp(2), dp(2), dp(2), dp(2));

        miniMap = new MapView(this);
        miniMap.onCreate(savedInstanceState);
        mapFrame.addView(miniMap, new FrameLayout.LayoutParams(MATCH, MATCH));

        TextView openMapChip = text("Lihat di Peta", 13, DARK, true);
        openMapChip.setPadding(dp(14), dp(8), dp(14), dp(8));
        openMapChip.setBackground(bg(Color.WHITE, 10, LINE));
        openMapChip.setElevation(dp(4));
        openMapChip.setOnClickListener(view -> openMap());

        FrameLayout.LayoutParams chipParams =
                new FrameLayout.LayoutParams(WRAP, WRAP);
        chipParams.gravity = Gravity.BOTTOM | Gravity.END;
        chipParams.setMargins(0, 0, dp(12), dp(12));
        mapFrame.addView(openMapChip, chipParams);

        LinearLayout.LayoutParams mapParams =
                new LinearLayout.LayoutParams(MATCH, dp(200));
        mapParams.setMargins(0, 0, 0, dp(12));
        content.addView(mapFrame, mapParams);

        bottomContainer = new LinearLayout(this);
        bottomContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(bottomContainer, new LinearLayout.LayoutParams(MATCH, WRAP));

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));

        // Bar bawah
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(Color.WHITE);
        bottomBar.setPadding(dp(16), dp(10), dp(16), dp(10));

        Button refresh = new Button(this);
        refresh.setText("Refresh");
        refresh.setAllCaps(false);
        refresh.setTextColor(NAVY);
        refresh.setBackground(bg(Color.WHITE, 12, NAVY));
        refresh.setOnClickListener(view -> {
            if (detailLoading || identifier.isEmpty()) return;
            loadBase();
            loadDetail();
        });

        Button viewMap = new Button(this);
        viewMap.setText("LIHAT POSISI DI PETA");
        viewMap.setTextColor(Color.WHITE);
        viewMap.setBackground(bg(NAVY, 12, 0));
        viewMap.setOnClickListener(view -> openMap());

        LinearLayout.LayoutParams refreshParams =
                new LinearLayout.LayoutParams(0, dp(52), 1);
        refreshParams.setMargins(0, 0, dp(10), 0);
        bottomBar.addView(refresh, refreshParams);
        bottomBar.addView(viewMap, new LinearLayout.LayoutParams(0, dp(52), 2));

        root.addView(bottomBar, new LinearLayout.LayoutParams(MATCH, WRAP));

        setContentView(root);

        miniMap.getMapAsync(map -> {
            miniMapLibre = map;
            map.getUiSettings().setAllGesturesEnabled(false);

            String key = BuildConfig.MAPTILER_API_KEY;
            if (key == null || key.trim().isEmpty()) {
                return;
            }

            map.setStyle(
                    "https://api.maptiler.com/maps/streets-v2/style.json?key="
                            + key.trim(),
                    style -> {
                        miniStyleReady = true;
                        miniMap.post(this::updateMiniMap);
                    }
            );
        });

        render();
    }

    private void loadBase() {
        ShipApiService.fetchShips(new ShipApiService.ShipsCallback() {
            @Override
            public void onSuccess(ArrayList<Ship> ships) {
                if (isFinishing() || isDestroyed()) return;

                for (Ship ship : ships) {
                    if (identifier.equals(ship.getIdentifier())) {
                        baseShip = ship;
                        break;
                    }
                }

                render();
                updateMiniMap();
            }

            @Override
            public void onError(String message) {
                // Kesalahan detail ditangani di loadDetail().
            }
        });
    }

    private void loadDetail() {
        detailLoading = true;
        detailError = null;
        render();

        ShipApiService.fetchShipDetail(
                identifier,
                new ShipApiService.ShipCallback() {
                    @Override
                    public void onSuccess(Ship ship) {
                        if (isFinishing() || isDestroyed()) return;

                        detailShip = ship;
                        detailLoading = false;
                        render();
                        updateMiniMap();
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing() || isDestroyed()) return;

                        detailLoading = false;
                        detailError = message;
                        render();
                    }
                }
        );
    }

    private void render() {
        topContainer.removeAllViews();
        bottomContainer.removeAllViews();

        if (detailLoading) {
            addCard(topContainer, loadingBanner());
        }

        if (detailError != null) {
            addCard(topContainer, errorBanner(detailError));
        }

        Ship s = current();

        if (s == null) {
            if (!detailLoading && detailError == null) {
                TextView empty = text("Data kapal tidak tersedia.", 15, DARK, false);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, dp(24), 0, dp(24));
                topContainer.addView(empty);
            }
            return;
        }

        boolean moving = s.speed > 0.5;

        LinearLayout header = newCard();
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView icon = text("🚢", 28, DARK, false);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(bg(SOFT_BLUE, 16, 0));
        header.addView(icon, new LinearLayout.LayoutParams(dp(64), dp(64)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(14), 0, 0, 0);

        info.addView(text(s.name, 20, NAVY, true));

        TextView idText = text(s.getIdentifierLabel(), 13, GRAY, false);
        idText.setTypeface(Typeface.MONOSPACE);
        idText.setPadding(0, dp(2), 0, dp(6));
        info.addView(idText);

        LinearLayout badges = new LinearLayout(this);
        badges.setOrientation(LinearLayout.HORIZONTAL);

        TextView statusBadge = badge(
                moving ? "● Berlayar" : "● Berhenti",
                moving ? Color.rgb(220, 252, 231) : Color.rgb(226, 232, 240),
                moving ? GREEN : GRAY
        );
        badges.addView(statusBadge);

        if (!clean(s.vesselType).isEmpty()) {
            TextView typeBadge = badge(s.vesselType,
                    Color.rgb(241, 245, 249), DARK);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(WRAP, WRAP);
            tp.setMargins(dp(8), 0, 0, 0);
            badges.addView(typeBadge, tp);
        }

        info.addView(badges);
        header.addView(info, new LinearLayout.LayoutParams(0, WRAP, 1));
        addCard(topContainer, header);

        LinearLayout posCard = newCard();
        posCard.addView(text("Posisi Terakhir", 16, NAVY, true));

        LinearLayout.LayoutParams rowGap = new LinearLayout.LayoutParams(MATCH, WRAP);
        rowGap.setMargins(0, dp(12), 0, 0);

        posCard.addView(tileRow(
                tile("Latitude", fmt("%.4f°", s.latitude)),
                tile("Longitude", fmt("%.4f°", s.longitude))
        ), rowGap);

        posCard.addView(tileRow(
                tile("Kecepatan", fmt("%.1f kn", s.speed)),
                tile("Haluan", s.hasCourse ? fmt("%.0f°", s.course) : "-")
        ), rowGap);

        LinearLayout updateTile = tile("Pembaruan", updateText(s));
        posCard.addView(updateTile, rowGap);
        addCard(topContainer, posCard);

        LinearLayout shipCard = newCard();
        shipCard.addView(text("Informasi Kapal", 16, NAVY, true));

        addInfoRow(shipCard, "Nama Kapal", s.name, false);
        addInfoRow(shipCard, "MMSI",
                s.mmsi.isEmpty() ? "Tidak tersedia" : s.mmsi, true);
        addInfoRow(shipCard, "IMO", s.imo.isEmpty() ? "-" : s.imo, true);
        addOptionalRow(shipCard, "Kode Kapal", s.kodeKapal, true);
        addOptionalRow(shipCard, "Call Sign", s.callSign, true);
        addOptionalRow(shipCard, "Bendera", s.flag, false);
        addOptionalRow(shipCard, "Tipe Kapal", s.vesselType, false);
        addOptionalRow(shipCard, "Status Navigasi", s.navStatus, false);
        addOptionalRow(shipCard, "Tujuan", s.destination, false);
        addOptionalRow(shipCard, "Nahkoda", s.captain, false);
        addCard(bottomContainer, shipCard);

        LinearLayout navCard = newCard();
        navCard.addView(text("Informasi Navigasi", 16, NAVY, true));

        addInfoRow(navCard, "Latitude", fmt("%.4f°", s.latitude), true);
        addInfoRow(navCard, "Longitude", fmt("%.4f°", s.longitude), true);
        addInfoRow(navCard, "Kecepatan", fmt("%.1f kn", s.speed), true);
        addInfoRow(navCard, "Course (COG)",
                s.hasCourse ? fmt("%.0f°", s.course) : "-", true);
        addInfoRow(navCard, "Waktu Pembaruan", updateText(s), true);
        addCard(bottomContainer, navCard);
    }

    private String updateText(Ship s) {
        if (!s.reportedAt.isEmpty()) return s.reportedAt;
        return relativeTime(s.updatedAt);
    }

    private String relativeTime(String raw) {
        if (raw == null || raw.equals("-") || raw.isEmpty()) return "-";
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                long then = java.time.OffsetDateTime.parse(raw)
                        .toInstant().toEpochMilli();
                long diff = Math.max(0, System.currentTimeMillis() - then);
                long minutes = diff / 60000;
                if (minutes < 1) return "Baru saja";
                if (minutes < 60) return minutes + " mnt lalu";
                long hours = minutes / 60;
                if (hours < 24) return hours + " jam lalu";
                return (hours / 24) + " hari lalu";
            }
        } catch (Exception ignored) {
        }
        return raw;
    }

    private void updateMiniMap() {
        Ship s = current();

        if (!miniStyleReady || miniMapLibre == null || s == null) return;
        if (!s.hasValidCoordinate()) return;

        LatLng position = new LatLng(s.latitude, s.longitude);

        miniMapLibre.clear();
        miniMapLibre.addMarker(
                new MarkerOptions().position(position).title(s.name)
        );
        miniMapLibre.moveCamera(CameraUpdateFactory.newLatLngZoom(position, 7));
    }

    private void openMap() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("open_map", true);
        intent.putExtra("focus_ship_id", identifier);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String fmt(String pattern, double value) {
        return String.format(Locale.US, pattern, value);
    }

    private String clean(String value) {
        if (value == null) return "";
        String v = value.trim();
        return v.equals("-") ? "" : v;
    }

    private GradientDrawable bg(int fill, int radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private TextView badge(String value, int fill, int color) {
        TextView b = text(value, 12, color, true);
        b.setPadding(dp(10), dp(3), dp(10), dp(3));
        b.setBackground(bg(fill, 20, 0));
        return b;
    }

    private LinearLayout newCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(bg(Color.WHITE, 16, LINE));
        return c;
    }

    private void addCard(LinearLayout parent, View card) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.setMargins(0, 0, 0, dp(12));
        parent.addView(card, p);
    }

    private LinearLayout tile(String label, String value) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setBackground(bg(Color.WHITE, 12, LINE));

        t.addView(text(label, 12, GRAY, false));

        TextView v = text(value, 15, DARK, true);
        v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        v.setPadding(0, dp(4), 0, 0);
        t.addView(v);
        return t;
    }

    private LinearLayout tileRow(View left, View right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, WRAP, 1);
        l.setMargins(0, 0, dp(5), 0);
        LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(0, WRAP, 1);
        r.setMargins(dp(5), 0, 0, 0);

        row.addView(left, l);
        row.addView(right, r);
        return row;
    }

    private void addInfoRow(LinearLayout parent, String label,
                            String value, boolean mono) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(11), 0, dp(11));

        TextView l = text(label, 14, GRAY, false);
        TextView v = text(value, 14, DARK, true);
        v.setGravity(Gravity.END);
        if (mono) v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        row.addView(l, new LinearLayout.LayoutParams(0, WRAP, 1));
        row.addView(v, new LinearLayout.LayoutParams(0, WRAP, 1));

        parent.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));

        View divider = new View(this);
        divider.setBackgroundColor(LINE);
        parent.addView(divider, new LinearLayout.LayoutParams(MATCH, dp(1)));
    }

    private void addOptionalRow(LinearLayout parent, String label,
                                String value, boolean mono) {
        if (clean(value).isEmpty()) return;
        addInfoRow(parent, label, value, mono);
    }

    private LinearLayout loadingBanner() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        b.setBackground(bg(SOFT_BLUE, 12, 0));

        ProgressBar pb = new ProgressBar(
                this, null, android.R.attr.progressBarStyleSmall);
        b.addView(pb, new LinearLayout.LayoutParams(dp(22), dp(22)));

        TextView t = text(
                "Mengambil detail terbaru dari server. Bisa memakan waktu ±30 detik.",
                13, BLUE, false);
        t.setPadding(dp(12), 0, 0, 0);
        b.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        return b;
    }

    private LinearLayout errorBanner(String message) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        b.setBackground(bg(Color.rgb(254, 226, 226), 12, 0));

        b.addView(text("Gagal memuat detail terbaru", 14,
                Color.rgb(153, 27, 27), true));
        b.addView(text(message, 13, Color.rgb(153, 27, 27), false));

        Button retry = new Button(this);
        retry.setText("Coba lagi");
        retry.setAllCaps(false);
        retry.setOnClickListener(view -> {
            if (detailLoading || identifier.isEmpty()) return;
            loadBase();
            loadDetail();
        });
        b.addView(retry, new LinearLayout.LayoutParams(WRAP, WRAP));
        return b;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (miniMap != null) miniMap.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (miniMap != null) miniMap.onResume();
    }

    @Override
    protected void onPause() {
        if (miniMap != null) miniMap.onPause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (miniMap != null) miniMap.onStop();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (miniMap != null) miniMap.onSaveInstanceState(outState);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (miniMap != null) miniMap.onLowMemory();
    }

    @Override
    protected void onDestroy() {
        if (miniMap != null) miniMap.onDestroy();
        super.onDestroy();
    }
}