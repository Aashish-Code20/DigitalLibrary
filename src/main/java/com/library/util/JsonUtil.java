package com.library.util;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Utility class for reading JSON request bodies and writing JSON HTTP responses.
 */
public class JsonUtil {

    public static final Gson GSON = new Gson();

    /**
     * Parses the incoming HTTP request body into a Gson JsonObject.
     * Returns an empty JsonObject if the body is empty or malformed.
     */
    public static JsonObject readJson(HttpServletRequest request) throws IOException {
        try {
            JsonObject obj = GSON.fromJson(request.getReader(), JsonObject.class);
            return obj != null ? obj : new JsonObject();
        } catch (JsonSyntaxException ex) {
            return new JsonObject();
        }
    }

    /**
     * Serializes `data` as JSON and sends it with the given HTTP status code.
     */
    public static void send(HttpServletResponse response, int status, Object data) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(GSON.toJson(data));
    }

    /**
     * Builds a simple {"message": "..."} JSON response object.
     */
    public static JsonObject message(String text) {
        JsonObject obj = new JsonObject();
        obj.addProperty("message", text);
        return obj;
    }

    /**
     * Safely extracts a trimmed string property from a JsonObject.
     */
    public static String getString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString().trim();
    }

    /**
     * Safely extracts an integer property from a JsonObject, or returns defaultValue.
     */
    public static int getInt(JsonObject obj, String key, int defaultValue) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return defaultValue;
        }
        try {
            return obj.get(key).getAsInt();
        } catch (Exception ex) {
            return defaultValue;
        }
    }
}
