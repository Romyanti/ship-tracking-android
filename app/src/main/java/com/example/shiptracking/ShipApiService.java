package com.example.shiptracking;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ShipApiService {

    private static final String TAG = "ShipApi";
    private static final String BASE_URL = "https://tracking.owa.my.id";

    // Endpoint detail bisa memakan waktu lama, jadi beri batas lebih panjang.
    private static final int LIST_TIMEOUT_MS = 20000;
    private static final int DETAIL_TIMEOUT_MS = 60000;

    private static final ExecutorService executor =
            Executors.newFixedThreadPool(3);
    private static final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    public interface ShipsCallback {
        void onSuccess(ArrayList<Ship> ships);
        void onError(String message);
    }

    public interface ShipCallback {
        void onSuccess(Ship ship);
        void onError(String message);
    }

    public static void fetchShips(ShipsCallback callback) {
        executor.execute(() -> {
            try {
                JSONObject response = request(
                        BASE_URL + "/ship-groups/last-positions",
                        LIST_TIMEOUT_MS
                );

                JSONArray items = extractItemsArray(response);
                if (items == null) {
                    throw new Exception("Format data kapal tidak sesuai.");
                }

                ArrayList<Ship> ships = new ArrayList<>();
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.optJSONObject(i);
                    if (item != null) {
                        ships.add(new Ship(item));
                    }
                }

                mainHandler.post(() -> callback.onSuccess(ships));

            } catch (Exception e) {
                Log.e(TAG, "fetchShips gagal: " + e);
                mainHandler.post(() -> callback.onError(describe(e)));
            }
        });
    }

    public static void fetchShipDetail(
            String identifier,
            ShipCallback callback
    ) {
        executor.execute(() -> {
            try {
                String cleanId = identifier == null ? "" : identifier.trim();
                if (cleanId.isEmpty()) {
                    throw new Exception("Identifier/MMSI kapal tidak tersedia.");
                }

                String encodedId = URLEncoder.encode(
                        cleanId,
                        StandardCharsets.UTF_8.name()
                );

                JSONObject response = request(
                        BASE_URL + "/ship-groups/last-positions/" + encodedId,
                        DETAIL_TIMEOUT_MS
                );

                JSONObject data = response.optJSONObject("data");
                if (data == null) {
                    JSONArray arr = response.optJSONArray("data");
                    if (arr != null && arr.length() > 0) {
                        data = arr.optJSONObject(0);
                    }
                }

                if (data == null) {
                    throw new Exception(
                            "Detail kapal tidak ditemukan dalam respons API."
                    );
                }

                Ship ship = new Ship(data);
                mainHandler.post(() -> callback.onSuccess(ship));

            } catch (Exception e) {
                Log.e(TAG, "fetchShipDetail gagal: " + e);
                mainHandler.post(() -> callback.onError(describe(e)));
            }
        });
    }

    private static JSONArray extractItemsArray(JSONObject response) {
        JSONObject data = response.optJSONObject("data");
        if (data != null) {
            JSONArray items = data.optJSONArray("items");
            if (items != null) return items;
        }
        JSONArray directData = response.optJSONArray("data");
        if (directData != null) return directData;
        return response.optJSONArray("items");
    }

    private static String describe(Exception e) {
        if (e instanceof java.net.SocketTimeoutException) {
            return "Server terlalu lama merespons (timeout).";
        }
        if (e instanceof java.net.UnknownHostException) {
            return "Tidak ada koneksi internet.";
        }
        String message = e.getMessage();
        return (message == null || message.trim().isEmpty())
                ? e.toString()
                : message;
    }

    private static JSONObject request(String address, int readTimeoutMs)
            throws Exception {
        if (BuildConfig.SHIP_GROUP_KEY == null
                || BuildConfig.SHIP_GROUP_KEY.trim().isEmpty()) {
            throw new Exception(
                    "SHIP_GROUP_KEY belum diatur di local.properties."
            );
        }

        long startTime = System.currentTimeMillis();

        URL url = new URL(address);
        HttpURLConnection connection =
                (HttpURLConnection) url.openConnection();

        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(readTimeoutMs);
            connection.setRequestProperty("Accept", "*/*");
            connection.setRequestProperty(
                    "X-Group-Key",
                    BuildConfig.SHIP_GROUP_KEY.trim()
            );

            int statusCode = connection.getResponseCode();

            InputStream stream = statusCode >= 200 && statusCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            StringBuilder result = new StringBuilder();

            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8)
                )) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        result.append(line);
                    }
                }
            }

            Log.d(TAG, "GET " + address + " -> HTTP " + statusCode
                    + " (" + (System.currentTimeMillis() - startTime) + " ms)");

            if (statusCode < 200 || statusCode >= 300) {
                throw new Exception("API error HTTP " + statusCode);
            }

            if (result.length() == 0) {
                throw new Exception("Respons API kosong.");
            }

            JSONObject json = new JSONObject(result.toString());

            if (!json.optBoolean("status", true)) {
                throw new Exception(
                        json.optString("message", "API mengembalikan error.")
                );
            }

            return json;
        } finally {
            connection.disconnect();
        }
    }
}