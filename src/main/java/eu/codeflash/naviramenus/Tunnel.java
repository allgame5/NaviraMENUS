package eu.codeflash.naviramenus;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Der Tunnel vom eigenen PC zum Relay (Ordner worldlink/). Er baut nur Verbindungen nach außen auf, deshalb braucht niemand
 * eine Portfreigabe im Router.
 *
 * <p>Eine TLS-Leitung bleibt offen. Will ein Freund in die Welt, meldet der Relay das darüber, und der Tunnel verbindet eine
 * zweite Leitung mit der Welt auf diesem PC. Nutzt nichts von Minecraft, damit er sich allein testen lässt.
 */
final class Tunnel {
	/** Adresse des Relays als „host:port#fingerabdruck“. */
	record Address(String host, int port, String pin) {
		private static final Pattern FORM = Pattern.compile("([\\w.-]+):(\\d{1,5})#([\\w-]{43})");

		/** {@code null}, wenn die Adresse unvollständig ist. */
		static Address parse(String text) {
			Matcher matcher = FORM.matcher(text == null ? "" : text.strip());
			return matcher.matches() && Integer.parseInt(matcher.group(2)) <= 65535 ? new Address(matcher.group(1), Integer.parseInt(matcher.group(2)), matcher.group(3)) : null;
		}

		boolean local() {
			return this.host.equals("localhost") || this.host.equals("127.0.0.1");
		}
	}

	/** Meldet sich bei Mojang mit dieser Kennung an. Der Relay fragt dort nach, der Zugang selbst geht nie an ihn. */
	interface Login {
		void join(String serverId) throws IOException;
	}

	/** Gründe, bei denen ein neuer Versuch nichts bringt. */
	enum Problem {
		LOGIN, OUTDATED, REPLACED, FULL
	}

	/** Aufrufe kommen aus dem Thread des Tunnels. */
	interface Listener {
		void online(String address);

		/** Die Leitung ist weg, der Tunnel versucht es weiter. */
		void waiting();

		void failed(Problem problem);
	}

	private static final int VERSION = 1;
	private static final int CONNECT_MILLIS = 10_000;
	/** Der Relay meldet sich alle 20 Sekunden. */
	private static final int SILENCE_MILLIS = 50_000;
	private static final int MAX_LINE = 1024;
	private static final int MAX_GUESTS = 24;

	private final Address relay;
	private final String name;
	private final long generation;
	private final int port;
	private final Login login;
	private final Listener listener;
	private final SSLContext tls;
	private final Set<Socket> guests = ConcurrentHashMap.newKeySet();
	/** Zählt schon vor dem Verbinden, damit auch ein übernommener Relay hier keine Threads ohne Ende starten kann. */
	private final AtomicInteger open = new AtomicInteger();
	private volatile boolean stopped;
	private volatile Socket line;

	Tunnel(Address relay, String name, long generation, int port, Login login, Listener listener) throws GeneralSecurityException {
		this.relay = relay;
		this.name = name;
		this.generation = generation;
		this.port = port;
		this.login = login;
		this.listener = listener;
		this.tls = SSLContext.getInstance("TLSv1.3");
		this.tls.init(null, new TrustManager[] { new Pinned(relay.pin()) }, null);
	}

	void start() {
		thread("Navira WorldLink", this::run);
	}

	/** Trennt alle, die über den Tunnel spielen. Kehrt sofort zurück. */
	void stop() {
		this.stopped = true;
		Socket open = this.line;
		thread("Navira WorldLink Ende", () -> {
			if (open != null) {
				try {
					send(open, message("stop"));
				} catch (IOException e) {
					// Die Leitung war schon weg, dann weiß es der Relay auch.
				}

				close(open);
			}

			this.guests.forEach(Tunnel::close);
		});
	}

	private void run() {
		int failures = 0;

		while (!this.stopped) {
			try {
				if (talk()) {
					failures = 0;
				}
			} catch (IOException | RuntimeException e) {
				if (!this.stopped) {
					System.err.println("[Navira Menus] WorldLink: " + e);
				}
			}

			if (this.stopped) {
				return;
			}

			this.listener.waiting();

			try {
				Thread.sleep(Math.min(30_000L, 1500L << Math.min(5, failures++)));
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	/** Eine Leitung von Anfang bis Ende. {@code true}: Die Welt war online. */
	private boolean talk() throws IOException {
		boolean online = false;

		try (Socket socket = connect()) {
			this.line = socket;

			// Genau beim Verbinden beendet: Dann hat stop() diese Leitung noch nicht gesehen.
			if (this.stopped) {
				return false;
			}

			InputStream in = new BufferedInputStream(socket.getInputStream());
			JsonObject hello = message("host");
			hello.addProperty("v", VERSION);
			hello.addProperty("name", this.name);
			hello.addProperty("generation", this.generation);
			send(socket, hello);

			for (String text = readLine(in); text != null; text = readLine(in)) {
				JsonObject message = JsonParser.parseString(text).getAsJsonObject();

				switch (text(message, "t")) {
					case "nonce" -> {
						try {
							this.login.join(hash(text(message, "nonce")));
						} catch (IOException e) {
							fail(Problem.LOGIN);
							return false;
						}

						send(socket, message("login"));
					}
					case "ready" -> {
						online = true;
						String address = text(message, "address");

						// Nur eine Welt dieses Relays, nichts anderes soll jemand weitergeben.
						if (!address.matches("[a-z0-9]{1,32}\\." + Pattern.quote(this.relay.host()) + "(:\\d{1,5})?") && !this.relay.local()) {
							throw new IOException("Unerwartete Adresse vom Relay");
						}

						this.listener.online(address);
					}
					case "open" -> {
						String id = text(message, "id");

						if (this.open.incrementAndGet() > MAX_GUESTS) {
							this.open.decrementAndGet();
						} else {
							thread("Navira WorldLink Gast", () -> {
								try {
									guest(id);
								} finally {
									this.open.decrementAndGet();
								}
							});
						}
					}
					case "ping" -> send(socket, message("pong"));
					case "error" -> {
						fail(switch (text(message, "code")) {
							case "outdated" -> Problem.OUTDATED;
							case "replaced" -> Problem.REPLACED;
							case "full" -> Problem.FULL;
							default -> Problem.LOGIN;
						});
						return online;
					}
					default -> { }
				}
			}
		}

		return online;
	}

	private void fail(Problem problem) {
		if (!this.stopped) {
			this.stopped = true;
			this.listener.failed(problem);
		}
	}

	/** Verbindet einen Freund mit der Welt auf diesem PC. */
	private void guest(String id) {
		try (Socket world = new Socket(); Socket far = connect()) {
			this.guests.add(far);
			world.setTcpNoDelay(true);
			world.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), this.port), CONNECT_MILLIS);
			far.setSoTimeout(0);
			JsonObject hello = message("data");
			hello.addProperty("id", id);
			send(far, hello);
			Thread back = thread("Navira WorldLink Gast 2", () -> {
				copy(world, far);
				finish(far);
			});
			copy(far, world);
			finish(world);
			// Die letzten Bytes der Welt, etwa der Grund für einen Rauswurf, dürfen noch ankommen.
			back.join(3000L);
		} catch (IOException e) {
			if (!this.stopped) {
				System.err.println("[Navira Menus] WorldLink, Gast: " + e);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			this.guests.removeIf(Socket::isClosed);
		}
	}

	private static void copy(Socket from, Socket to) {
		try {
			from.getInputStream().transferTo(to.getOutputStream());
		} catch (IOException e) {
			// Eine Seite hat aufgelegt.
		}
	}

	private static void finish(Socket socket) {
		try {
			socket.shutdownOutput();
		} catch (IOException e) {
			close(socket);
		}
	}

	private Socket connect() throws IOException {
		Socket plain = new Socket();

		try {
			plain.setTcpNoDelay(true);
			plain.connect(new InetSocketAddress(this.relay.host(), this.relay.port()), CONNECT_MILLIS);
			plain.setSoTimeout(SILENCE_MILLIS);
			SSLSocket socket = (SSLSocket) this.tls.getSocketFactory().createSocket(plain, this.relay.host(), this.relay.port(), true);
			socket.startHandshake();
			return socket;
		} catch (IOException | RuntimeException e) {
			close(plain);
			throw e;
		}
	}

	/** Muss exakt so auch im Relay stehen (relay.js, loginHash). */
	private String hash(String nonce) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(("worldlink|" + nonce + "|" + this.relay.pin()).getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	private static JsonObject message(String type) {
		JsonObject message = new JsonObject();
		message.addProperty("t", type);
		return message;
	}

	private static String text(JsonObject message, String key) {
		return message.has(key) ? message.get(key).getAsString() : "";
	}

	private static void send(Socket socket, JsonObject message) throws IOException {
		byte[] bytes = (message + "\n").getBytes(StandardCharsets.UTF_8);
		OutputStream out = socket.getOutputStream();

		synchronized (socket) {
			out.write(bytes);
			out.flush();
		}
	}

	private static String readLine(InputStream in) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();

		for (int next = in.read(); next >= 0; next = in.read()) {
			if (next == '\n') {
				return bytes.toString(StandardCharsets.UTF_8);
			}

			if (bytes.size() >= MAX_LINE) {
				throw new IOException("Zeile zu lang");
			}

			bytes.write(next);
		}

		return null;
	}

	private static void close(Socket socket) {
		try {
			socket.close();
		} catch (IOException e) {
			// Schon zu.
		}
	}

	private static Thread thread(String name, Runnable work) {
		Thread thread = new Thread(work, name);
		thread.setDaemon(true);
		thread.start();
		return thread;
	}

	/** Das Zertifikat ist selbst erstellt. Statt einer Zertifizierungsstelle zählt genau dieser eine Schlüssel. */
	private record Pinned(String pin) implements X509TrustManager {
		@Override
		public void checkServerTrusted(X509Certificate[] chain, String type) throws CertificateException {
			try {
				byte[] hash = MessageDigest.getInstance("SHA-256").digest(chain[0].getPublicKey().getEncoded());

				if (Base64.getUrlEncoder().withoutPadding().encodeToString(hash).equals(this.pin)) {
					return;
				}
			} catch (GeneralSecurityException e) {
				throw new CertificateException(e);
			}

			throw new CertificateException("Der Relay hat einen anderen Schlüssel als erwartet");
		}

		@Override
		public void checkClientTrusted(X509Certificate[] chain, String type) throws CertificateException {
			throw new CertificateException();
		}

		@Override
		public X509Certificate[] getAcceptedIssuers() {
			return new X509Certificate[0];
		}
	}
}
