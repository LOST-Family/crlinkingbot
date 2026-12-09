package crlinkingbot.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

class HintergrundTest {

	@Test
	void runtimeExceptionLoestFehlermeldungAus() throws Exception {
		final CompletableFuture<Throwable> gemeldet = new CompletableFuture<>();
		// So stirbt ein Befehl in der Praxis: getString auf einem fehlenden Feld.
		final Thread t = Hintergrund.starte("test", () -> new JSONObject().getString("error"),
				gemeldet::complete);
		t.join(5000);
		assertTrue(gemeldet.get(1, TimeUnit.SECONDS) instanceof JSONException);
	}

	@Test
	void errorLoestFehlermeldungAus() throws Exception {
		final CompletableFuture<Throwable> gemeldet = new CompletableFuture<>();
		final Thread t = Hintergrund.starte("test", () -> {
			throw new NoClassDefFoundError("crlinkingbot/Weg");
		}, gemeldet::complete);
		t.join(5000);
		assertTrue(gemeldet.get(1, TimeUnit.SECONDS) instanceof NoClassDefFoundError);
	}

	@Test
	void ohneFehlerKeineMeldung() {
		final AtomicReference<Throwable> gemeldet = new AtomicReference<>();
		Hintergrund.lauf("test", () -> {
		}, gemeldet::set);
		assertNull(gemeldet.get());
	}

	@Test
	void fehlerImFehlerpfadWirdGeschluckt() {
		Hintergrund.lauf("test", () -> {
			throw new IllegalStateException("eins");
		}, f -> {
			throw new IllegalStateException("zwei");
		});
	}

	@Test
	void kurzerText() {
		assertEquals("IllegalStateException", Hintergrund.kurz(new IllegalStateException()));
		assertEquals("IllegalStateException: x", Hintergrund.kurz(new IllegalStateException("x")));
		assertTrue(Hintergrund.kurz(new RuntimeException("a".repeat(1000))).length() < 400);
	}
}
