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

	@Test
	void suchePasstInDieDreiSekundenDerAutovervollstaendigung() throws Exception {
		// Ein hängender CR-Manager nimmt die Verbindung an, antwortet aber nicht.
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", ex -> {
			try {
				Thread.sleep(10_000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			ex.close();
		});
		server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> {
			Thread t = new Thread(r);
			t.setDaemon(true);
			return t;
		}));
		server.start();
		final long start = System.nanoTime();
		final JSONObject r = LostCRManagerClient
				.searchLinkedPlayers("http://127.0.0.1:" + server.getAddress().getPort(), "x", "abc");
		final long ms = (System.nanoTime() - start) / 1_000_000;
		assertFalse(r.getBoolean("success"));
		assertTrue(ms < 2800, "Suche brauchte " + ms + " ms, Discord wartet nur 3 s");
	}
}
