package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.OutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Random;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.FrontController;
import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.GameCookie;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlayDelegate;
import net.arnx.jsonic.JSON;

/**
 * Compares the replies with the recorded games of reversigo.
 *
 * The records are those of reversikotlin and the other versions. Never change them to match this server.
 * This server names the JSON fields differently, so the test translates the settings and the replies.
 */
class GoldenTest {
	private static final Path GOLDEN = Path.of("testdata/golden");

	private static final PrintStream OUT = System.out;

	/** The controller prints every event, which takes longer than the games. */
	@BeforeAll static void silence() { System.setOut(new PrintStream(OutputStream.nullOutputStream())); }
	@AfterAll static void restore() { System.setOut(OUT); }

	private static final class Sequence extends Random {
		private long state;
		Sequence(long seed) { state = seed; }
		@Override public int nextInt(int bound) {
			state = state * 6364136223846793005L + 1442695040888963407L;
			return (int) Long.remainderUnsigned(state >>> 33, bound);
		}
	}

	private static final class Player {
		final Map<String, Object> session = new HashMap<>();
		final HttpSession httpSession;
		final Sequence random;
		String gameCookie;
		boolean starts;
		boolean dropped;
		Player(long seed) {
			random = new Sequence(seed);
			httpSession = fake(HttpSession.class, (proxy, method, args) -> {
				if (method.getName().equals("getAttribute")) return session.computeIfAbsent((String) args[0], name -> newGame());
				if (method.getName().equals("setAttribute")) {
					Object value = args[1];
					if (value instanceof ReversiPlay play) play.setR(random);
					session.put((String) args[0], value);
				}
				return null;
			});
		}
		/** What the controller would make itself, but with the recorded random numbers. */
		private ReversiPlay newGame() {
			ReversiPlay play;
			if (gameCookie != null) {
				play = GameCookie.decode(gameCookie);
			} else if (starts) {
				play = new ReversiPlay();
				play.setmGameEndSts(1);		// so that resume starts a new game
			} else if (dropped) {
				// Without any cookie reversigo plays on a new game, and this server answers 409 (see FrontControllerTest).
				play = new ReversiPlay();
				play.getmSetting().setmType(ReversiConst.DEF_TYPE_NOR);	// the default of reversigo
				play.reset();
			} else {
				return null;
			}
			play.setR(random);
			play.setmDelegate(new ReversiPlayDelegate(new FrontController()));
			return play;
		}
		Reply send(String encodedForm) throws Exception {
			Map<String, String> fields = new HashMap<>();
			for (String pair : encodedForm.split("&")) {
				int equals = pair.indexOf('=');
				String key = equals < 0 ? pair : pair.substring(0, equals);
				String value = equals < 0 ? "" : pair.substring(equals + 1);
				fields.put(URLDecoder.decode(key, StandardCharsets.UTF_8), URLDecoder.decode(value, StandardCharsets.UTF_8));
			}
			if (fields.containsKey("para")) fields.put("para", fields.get("para").replaceAll("\"(\\w+)\":", "\"m$1\":"));
			starts = "setSetting".equals(fields.get("func")) || "resume".equals(fields.get("func"));
			HttpServletRequest request = fake(HttpServletRequest.class, (proxy, method, args) -> {
				if (method.getName().equals("getMethod")) return "POST";
				if (method.getName().equals("getParameter")) return fields.get(args[0]);
				if (method.getName().equals("getSession")) return httpSession;
				if (method.getName().equals("isSecure")) return false;
				if (method.getName().equals("getCookies")) return gameCookie == null ? null : new Cookie[] { new Cookie("reversi-game", gameCookie) };
				return null;
			});
			StringWriter body = new StringWriter();
			Cookie[] issued = new Cookie[1];
			int[] status = { 200 };
			PrintWriter writer = new PrintWriter(body, true);
			HttpServletResponse response = fake(HttpServletResponse.class, (proxy, method, args) -> {
				if (method.getName().equals("getWriter")) return writer;
				if (method.getName().equals("addCookie")) issued[0] = (Cookie) args[0];
				if (method.getName().equals("setStatus")) status[0] = (Integer) args[0];
				return null;
			});
			new FrontController().service(request, response);
			if (issued[0] != null) gameCookie = issued[0].getMaxAge() == 0 ? null : issued[0].getValue();
			return new Reply(status[0], likeGo(body.toString()), issued[0] == null ? "" : likeGo(issued[0]));
		}
	}

	private record Reply(int status, String body, String cookie) { }

	private static String likeGo(String json) {
		Map<?, ?> reply = (Map<?, ?>) JSON.decode(json);
		StringBuilder text = new StringBuilder("{\"Auth\":").append(JSON.encode(reply.get("auth"))).append(",\"Callbacks\":{\"Funcs\":[");
		String separator = "";
		List<?> events = (List<?>) ((Map<?, ?>) reply.get("callbacks")).get("funcs");
		for (Object item : events == null ? List.of() : events) {
			Map<?, ?> event = (Map<?, ?>) item;
			text.append(separator).append("{\"Function\":").append(JSON.encode(event.get("func")));
			for (int i = 1; i <= 5; i++) {
				Object value = event.get("param" + i);
				text.append(",\"Param").append(i).append("\":").append(JSON.encode(value == null ? "" : value));
			}
			text.append('}');
			separator = ",";
		}
		return text.append("]}}").toString();
	}

	private static String likeGo(Cookie cookie) {
		return cookie.getName() + "=" + cookie.getValue() + "; Path=" + cookie.getPath() + "; Max-Age=" + cookie.getMaxAge()
				+ (cookie.isHttpOnly() ? "; HttpOnly" : "") + (cookie.getSecure() ? "; Secure" : "")
				+ "; SameSite=" + cookie.getAttribute("SameSite");
	}

	@SuppressWarnings("unchecked")
	private static <T> T fake(Class<T> type, InvocationHandler handler) {
		return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler);
	}

	@Test
	void twoPlayerRepliesMatchByteForByte() throws Exception {
		Player player = new Player(1);
		StringBuilder transcript = new StringBuilder();
		String[] names = { "no command", "unknown command", "setSetting", "black 2,4", "white 2,5", "illegal 0,0", "off board 8,0", "reset" };
		String[] forms = { "", "func=unknown", "func=setSetting&para=%7B%22Mode%22%3A1%2C%22MasuCnt%22%3A8%7D",
				"func=reversiPlay&y=2&x=4", "func=reversiPlay&y=2&x=5", "func=reversiPlay&y=0&x=0", "func=reversiPlay&y=8&x=0", "func=reset" };
		for (int i = 0; i < forms.length; i++) transcript.append("== ").append(names[i]).append('\n').append(player.send(forms[i]).body()).append('\n');
		assertEquals(Files.readString(GOLDEN.resolve("two_player.golden")), transcript.toString());
	}

	@Test
	void fullGameMatchesRecordedDigest() throws Exception {
		Player player = new Player(1);
		MessageDigest hash = MessageDigest.getInstance("SHA-256");
		hash.update(player.send(twoPlayers(6)).body().getBytes(StandardCharsets.UTF_8));
		int moves = 0;
		boolean ended = false, progressed = true;
		while (progressed && !ended) {
			progressed = false;
			for (int square = 0; square < 36; square++) {
				String body = player.send("func=reversiPlay&y=" + square / 6 + "&x=" + square % 6).body();
				hash.update(body.getBytes(StandardCharsets.UTF_8));
				if (!body.contains("そのマスには置けません。")) { moves++; progressed = true; }
				if (body.contains("ゲーム終了")) { ended = true; break; }
			}
		}
		assertEquals(Files.readString(GOLDEN.resolve("full_game.golden")), "moves=" + moves + " sha256=" + HexFormat.of().formatHex(hash.digest()) + "\n");
	}

	@Test void weakGamesMatch() throws Exception { replay("mode0-type0-", 24); }
	@Test void normalGamesMatch() throws Exception { replay("mode0-type1-", 24); }
	@Test void strongGamesMatch() throws Exception { replay("mode0-type2-", 24); }
	@Test void fairlyStrongGamesMatch() throws Exception { replay("mode0-type3-", 24); }
	@Test void twoPlayerGamesMatch() throws Exception { replay("mode1-", 6); }

	private static void replay(String kind, int wantGames) throws Exception {
		int games = 0;
		for (String line : Files.readAllLines(GOLDEN.resolve("cpu_games.jsonl"))) {
			if (!line.startsWith("{\"name\":\"" + kind)) continue;
			games++;
			Map<?, ?> game = (Map<?, ?>) JSON.decode(line);
			Player player = new Player(((Number) game.get("seed")).longValue());
			int index = 0;
			for (Object item : (List<?>) game.get("steps")) {
				Map<?, ?> step = (Map<?, ?>) item;
				player.dropped = Boolean.TRUE.equals(step.get("drop_session"));
				if (player.dropped) player.session.clear();
				Reply reply = player.send((String) step.get("form"));
				assertEquals(step.get("status") + " " + step.get("body") + " " + step.get("cookie"),
						reply.status() + " " + digest(reply.body()) + " " + (reply.cookie().isEmpty() ? "" : digest(reply.cookie())),
						game.get("name") + " step " + index++ + " (" + step.get("form") + ")\ncookie: " + reply.cookie() + "\nbody: " + reply.body());
			}
		}
		assertEquals(wantGames, games, "recorded games of " + kind);
	}

	private static String twoPlayers(int size) { return "func=setSetting&para=%7B%22Mode%22%3A1%2C%22MasuCnt%22%3A" + size + "%7D"; }
	private static String digest(String text) throws Exception {
		byte[] bytes = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
		return HexFormat.of().formatHex(bytes, 0, 8);
	}
}
