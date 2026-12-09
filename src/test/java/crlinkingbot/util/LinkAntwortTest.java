package crlinkingbot.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

class LinkAntwortTest {

	@Test
	void kleinesOWirdNull() {
		assertEquals("#2PY08", LinkAntwort.normalisiereTag("#2pyo8"));
		assertEquals("#2PY08", LinkAntwort.normalisiereTag("2PYO8"));
		assertEquals("#2PY08", LinkAntwort.normalisiereTag("  #2py 08 "));
	}

	@Test
	void fehlergrundAusData() {
		final JSONObject r = new JSONObject().put("success", false).put("data",
				new JSONObject().put("success", false).put("error", "Player already linked to another user")
						.put("linkedUserId", "123"));
		assertEquals("Dieser Spieler-Tag ist bereits verknüpft (mit <@123>).", LinkAntwort.fehlergrund(r));
	}

	@Test
	void ohneGrundNull() {
		assertNull(LinkAntwort.fehlergrund(new JSONObject().put("success", false)));
	}
}
