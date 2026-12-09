package crlinkingbot.services;

import crlinkingbot.Bot;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * HTTP client for calling the lostcrmanager REST API.
 */
public class LostCRManagerClient {
    
    /**
     * Link a player tag to a Discord user via the lostcrmanager API
     * 
     * @param playerTag The Clash Royale player tag (e.g., #ABC123)
     * @param userId The Discord user ID
     * @return JSONObject with response or null on error
     */
    public static JSONObject linkPlayer(String playerTag, String userId) {
        try {
            String apiUrl = Bot.getLostCRManagerUrl() + "/api/link";
            System.out.println("Calling lostcrmanager API: " + apiUrl + " for user " + userId + " with tag " + playerTag);
            
            // Build request body
            JSONObject requestBody = new JSONObject();
            requestBody.put("tag", playerTag);
            requestBody.put("userId", userId);
            requestBody.put("source", "ticket-autolink");
            
            // Create HTTP connection
            URL url = new URL(apiUrl);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + Bot.getLostCRManagerSecret());
            connection.setDoOutput(true);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            
            // Send request
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }
            
            // Read response
            int responseCode = connection.getResponseCode();
            System.out.println("API response code: " + responseCode);
            
            StringBuilder response = new StringBuilder(antwortLesen(connection, responseCode));
            
            String responseBody = response.toString();
            System.out.println("API response body: " + responseBody);
            
            // Parse response
            JSONObject result = new JSONObject();
            result.put("statusCode", responseCode);
            result.put("success", responseCode >= 200 && responseCode < 300);
            
            if (!responseBody.isEmpty()) {
                try {
                    JSONObject responseJson = new JSONObject(responseBody);
                    result.put("data", responseJson);
                } catch (Exception e) {
                    result.put("message", responseBody);
                }
            }
            
            return result;
        } catch (Exception e) {
            System.out.println("Error calling lostcrmanager API: " + e);
            e.printStackTrace();
            JSONObject errorResult = new JSONObject();
            errorResult.put("success", false);
            errorResult.put("error", e.getMessage());
            return errorResult;
        }
    }

    /**
     * Search linked players by query string for autocomplete
     *
     * @param query The partial player name or tag to search for
     * @return JSONObject with a "players" array or error info
     */
    public static JSONObject searchLinkedPlayers(String query) {
        return searchLinkedPlayers(Bot.getLostCRManagerUrl(), Bot.getLostCRManagerSecret(), query);
    }

    /** Wie {@link #searchLinkedPlayers(String)}, mit Adresse und Geheimnis von außen (für Tests). */
    static JSONObject searchLinkedPlayers(String baseUrl, String secret, String query) {
        try {
            String encodedQuery = java.net.URLEncoder.encode(query, StandardCharsets.UTF_8);
            String apiUrl = baseUrl + "/api/search-linked?q=" + encodedQuery;

            URL url = new URL(apiUrl);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Authorization", "Bearer " + secret);
            // Discord verwirft eine Autovervollständigung nach 3 s; länger warten hilft
            // niemandem (CR-Manager liegt auf derselben Maschine).
            connection.setConnectTimeout(1000);
            connection.setReadTimeout(1500);

            int responseCode = connection.getResponseCode();
            StringBuilder response = new StringBuilder(antwortLesen(connection, responseCode));

            JSONObject result = new JSONObject();
            result.put("statusCode", responseCode);
            result.put("success", responseCode >= 200 && responseCode < 300);
            if (!response.toString().isEmpty()) {
                try {
                    JSONObject responseJson = new JSONObject(response.toString());
                    result.put("data", responseJson);
                } catch (Exception e) {
                    result.put("message", response.toString());
                }
            }
            return result;
        } catch (Exception e) {
            System.out.println("Error calling lostcrmanager search-linked API: " + e);
            JSONObject errorResult = new JSONObject();
            errorResult.put("success", false);
            errorResult.put("error", e.getMessage());
            return errorResult;
        }
    }

    /**
     * Request a restart of the lostcrmanager bot via its management API.
     * Permission (admin or restart role) is enforced server-side based on the
     * given Discord user ID.
     *
     * @param discordUserId The Discord user ID of the user requesting the restart
     * @return JSONObject with response
     */
    public static JSONObject restartCRManager(String discordUserId) {
        try {
            String apiUrl = Bot.getLostCRManagerManageUrl() + "/api/manage/restart";
            System.out.println("Calling lostcrmanager restart API: " + apiUrl + " for user " + discordUserId);

            JSONObject requestBody = new JSONObject();
            requestBody.put("discordUserId", discordUserId);

            URL url = new URL(apiUrl);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            String manageToken = Bot.getLostCRManagerManageToken();
            if (manageToken != null && !manageToken.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + manageToken);
            }
            connection.setDoOutput(true);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);

            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            int responseCode = connection.getResponseCode();
            StringBuilder response = new StringBuilder(antwortLesen(connection, responseCode));

            System.out.println("Restart API response (" + responseCode + "): " + response);

            JSONObject result = new JSONObject();
            result.put("statusCode", responseCode);
            result.put("success", responseCode >= 200 && responseCode < 300);
            if (!response.toString().isEmpty()) {
                try {
                    JSONObject responseJson = new JSONObject(response.toString());
                    result.put("data", responseJson);
                } catch (Exception e) {
                    result.put("message", response.toString());
                }
            }
            return result;
        } catch (Exception e) {
            System.out.println("Error calling lostcrmanager restart API: " + e);
            JSONObject errorResult = new JSONObject();
            errorResult.put("success", false);
            errorResult.put("connectionError", true);
            errorResult.put("error", e.getMessage());
            return errorResult;
        }
    }

    /**
     * Remove a player's clan membership and link
     *
     * @param playerTag The Clash Royale player tag (e.g., #ABC123)
     * @return JSONObject with response
     */
    public static JSONObject removePlayer(String playerTag) {
        try {
            String apiUrl = Bot.getLostCRManagerUrl() + "/api/remove";

            JSONObject requestBody = new JSONObject();
            requestBody.put("tag", playerTag);

            URL url = new URL(apiUrl);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + Bot.getLostCRManagerSecret());
            connection.setDoOutput(true);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);

            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            int responseCode = connection.getResponseCode();
            StringBuilder response = new StringBuilder(antwortLesen(connection, responseCode));

            JSONObject result = new JSONObject();
            result.put("statusCode", responseCode);
            result.put("success", responseCode >= 200 && responseCode < 300);
            if (!response.toString().isEmpty()) {
                try {
                    JSONObject responseJson = new JSONObject(response.toString());
                    result.put("data", responseJson);
                } catch (Exception e) {
                    result.put("message", response.toString());
                }
            }
            return result;
        } catch (Exception e) {
            System.out.println("Error calling lostcrmanager remove API: " + e);
            JSONObject errorResult = new JSONObject();
            errorResult.put("success", false);
            errorResult.put("error", e.getMessage());
            return errorResult;
        }
    }

    /**
     * Liest den Body einer Antwort. Bei Fehlerstatus ohne Body ist
     * getErrorStream() null; new InputStreamReader(null) warf dann eine NPE, der
     * Statuscode ging verloren und der Aufrufer hielt die Gegenseite für tot.
     */
    static String antwortLesen(HttpURLConnection connection, int responseCode) throws java.io.IOException {
        java.io.InputStream strom = responseCode >= 200 && responseCode < 300 ? connection.getInputStream()
                : connection.getErrorStream();
        if (strom == null) {
            return "";
        }
        StringBuilder antwort = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(strom, StandardCharsets.UTF_8))) {
            String zeile;
            while ((zeile = br.readLine()) != null) {
                antwort.append(zeile.trim());
            }
        }
        return antwort.toString();
    }
}
