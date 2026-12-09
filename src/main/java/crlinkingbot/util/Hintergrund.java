package crlinkingbot.util;

import java.util.function.Consumer;

/**
 * Startet die Arbeit eines Slash-Befehls nach deferReply in einem eigenen Thread.
 *
 * Wirft die Arbeit irgendetwas (RuntimeException aus org.json, eine
 * InsufficientPermissionException von JDA, ein Error wie NoClassDefFoundError),
 * stirbt ein nackter Thread still: die Interaktion bleibt für den Nutzer ewig
 * bei „denkt nach…“ stehen. Hier wird stattdessen {@code beiFehler} aufgerufen,
 * damit der Befehl wenigstens eine Fehlermeldung zeigt.
 */
public final class Hintergrund {

	private Hintergrund() {
	}

	public static Thread starte(String name, Runnable arbeit, Consumer<Throwable> beiFehler) {
		final Thread thread = new Thread(() -> lauf(name, arbeit, beiFehler), name);
		thread.start();
		return thread;
	}

	/** Führt die Arbeit im aufrufenden Thread aus (für Tests und {@link #starte}). */
	static void lauf(String name, Runnable arbeit, Consumer<Throwable> beiFehler) {
		try {
			arbeit.run();
		} catch (Throwable fehler) {
			System.out.println("Fehler in " + name + ": " + fehler);
			fehler.printStackTrace();
			try {
				beiFehler.accept(fehler);
			} catch (Throwable auchDas) {
				System.out.println("Fehlermeldung für " + name + " ließ sich nicht senden: " + auchDas);
			}
		}
	}

	/** Kurzer Text für den Nutzer, ohne Stacktrace. */
	public static String kurz(Throwable fehler) {
		final String text = fehler.getMessage();
		final String art = fehler.getClass().getSimpleName();
		if (text == null || text.isBlank()) {
			return art;
		}
		final String gekuerzt = text.length() > 300 ? text.substring(0, 300) + "…" : text;
		return art + ": " + gekuerzt;
	}
}
