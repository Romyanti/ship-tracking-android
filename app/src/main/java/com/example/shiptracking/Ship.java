package com.example.shiptracking;

import org.json.JSONObject;

public class Ship {
    public String shipId = "";
    public String name = "Unknown vessel";
    public String mmsi = "";
    public String imo = "";
    public double latitude;
    public double longitude;
    public double speed;

    public double heading;
    public boolean hasCourse;
    public double course;

    public String updatedAt = "-";
    public String reportedAt = "";

    public String kodeKapal = "";
    public String callSign = "";
    public String flag = "";
    public String vesselType = "";
    public String navStatus = "";
    public String destination = "";
    public String captain = "";

    public Ship(JSONObject json) {
        if (json == null) return;

        JSONObject info = json.optJSONObject("ship");
        JSONObject pos = json.optJSONObject("position");

        shipId = first(
                str(json, "shipId"),
                str(json, "ship_id"),
                str(info, "ship_id"),
                str(info, "shipId")
        );

        name = first(
                str(json, "vesselName"),
                str(json, "vessel_name"),
                str(json, "nama_kapal"),
                str(info, "nama_kapal"),
                str(info, "vessel_name"),
                str(json, "name")
        );
        if (name.isEmpty()) name = "Unknown vessel";

        imo = first(str(json, "imo"), str(info, "imo"));
        mmsi = first(str(json, "mmsi"), str(info, "mmsi"));

        // Fallback jika API menaruh MMSI 9 digit di field IMO tanpa mengisi MMSI.
        if (mmsi.isEmpty() && imo.matches("\\d{9}")) {
            mmsi = imo;
        }

        JSONObject src = pos != null ? pos : json;
        latitude = src.optDouble("latitude", json.optDouble("latitude", 0));
        longitude = src.optDouble("longitude", json.optDouble("longitude", 0));
        speed = src.optDouble("speed", json.optDouble("speed", 0));

        if (pos != null && pos.has("course") && !pos.isNull("course")) {
            course = pos.optDouble("course", 0);
            hasCourse = true;
            heading = course;
        } else if (json.has("course") && !json.isNull("course")) {
            course = json.optDouble("course", 0);
            hasCourse = true;
            heading = course;
        } else if (json.has("heading") && !json.isNull("heading")) {
            course = json.optDouble("heading", 0);
            hasCourse = true;
            heading = course;
        }

        String updated = first(
                str(json, "updatedAt"),
                str(json, "updated_at"),
                str(json, "fetched_at"),
                str(pos, "updated_at")
        );
        updatedAt = updated.isEmpty() ? "-" : updated;
        reportedAt = first(str(pos, "reported_at"), str(json, "reported_at"));

        kodeKapal = first(str(json, "kode_kapal"), str(info, "kode_kapal"));
        callSign = first(str(json, "callsign"), str(json, "call_sign"), str(info, "callsign"));
        flag = first(str(json, "flag"), str(info, "flag"));
        vesselType = first(str(json, "vessel_type"), str(json, "vesselType"), str(info, "vessel_type"));
        navStatus = first(str(json, "status"), str(json, "nav_status"), str(info, "status"));
        destination = first(str(json, "destination"), str(info, "destination"));
        captain = first(str(json, "captain_name"), str(json, "captain"), str(info, "captain_name"));
    }

    private static String str(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return "";
        String v = o.optString(key, "").trim();
        return (v.isEmpty() || v.equalsIgnoreCase("null")) ? "" : v;
    }

    private static String first(String... values) {
        for (String v : values) {
            if (v != null && !v.isEmpty()) return v;
        }
        return "";
    }

    public boolean hasValidCoordinate() {
        if (Double.isNaN(latitude) || Double.isNaN(longitude)) return false;
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) return false;
        return !(latitude == 0.0 && longitude == 0.0);
    }

    public String getIdentifier() {
        if (!mmsi.isEmpty()) return mmsi;
        if (!imo.isEmpty()) return imo;
        return shipId;
    }

    public String getIdentifierLabel() {
        if (!mmsi.isEmpty()) {
            return "MMSI: " + mmsi;
        }
        if (!imo.isEmpty()) {
            return "MMSI: -  ·  IMO: " + imo;
        }
        if (!shipId.isEmpty()) {
            return "MMSI: -  ·  ID: " + shipId;
        }
        return "MMSI: -";
    }
}