package crlinkingbot.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

/** Gegen einen Wegwerf-HTTP-Server auf der Schleife, kein echter CR-Manager. */
class LostCRManagerClientTest {

	private HttpServer server;

	private String starte(int status, String body) throws Exception {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", ex -> {
			if (body == null) {
				ex.sendResponseHeaders(status, -1); // Antwort ganz ohne Body
			} else {
				final byte[] b = body.getBytes(StandardCharsets.UTF_8);
				ex.sendResponseHeaders(status, b.length);
				ex.getResponseBody().write(b);
			}
			ex.close();
		});
		server.start();
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterEach
	void stop() {
		if (server != null) {
			server.stop(0);
		}
	}

	@Test
	void fehlerOhneBodyBehaeltDenStatus() throws Exception {
		// getErrorStream() ist hier null; vorher warf InputStreamReader(null) eine NPE,
		// der Status ging verloren und /restartcrmanager meldete „nicht erreichbar“
		// statt „keine Berechtigung“.
		final JSONObject r = LostCRManagerClient.searchLinkedPlayers(starte(403, null), "x", "abc");
		assertFalse(r.getBoolean("success"));
		assertEquals(403, r.optInt("statusCode", -1));
	}

	@Test
	void fehlerMitBodyWirdGelesen() throws Exception {
		final JSONObject r = LostCRManagerClient.searchLinkedPlayers(starte(500, "{\"error\":\"Database error\"}"),
				"x", "abc");
		assertEquals(500, r.getInt("statusCode"));
		assertEquals("Database error", r.getJSONObject("data").getString("error"));
	}

	@Test
	void erfolg() throws Exception {
		final JSONObject r = LostCRManagerClient
				.searchLinkedPlayers(starte(200, "{\"success\":true,\"players\":[]}"), "x", "abc");
		assertTrue(r.getBoolean("success"));
		assertEquals(0, r.getJSONObject("data").getJSONArray("players").length());
	}
}
