package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.FrontController;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.CallbacksJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.FuncsJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlayDelegate;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPoint;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;

/** Plays whole games with fixed random numbers and compares every event with a recorded result. */
class ReversiPlayGameTest {
	private static final int CPU = ReversiConst.DEF_MODE_ONE;
	private static final int TWO = ReversiConst.DEF_MODE_TWO;
	private static final int BLACK = ReversiConst.REVERSI_STS_BLACK;
	private static final int WHITE = ReversiConst.REVERSI_STS_WHITE;

	private static PrintStream out;

	/** The controller prints every event, which makes the output of whole games very long. */
	@BeforeAll
	static void silence() {
		out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()) {
			@Override
			public void println(String text) {
			}
		});
	}

	@AfterAll
	static void restoreOutput() {
		System.setOut(out);
	}

	/** A game together with the board that a page would show. */
	private static class Game {
		final ReversiPlay play = new ReversiPlay();
		final int size;
		final int[][] stones;
		final int[][] marks;
		int events = 0;
		int hash = 0;
		int turns = 0;
		int passes = 0;
		String last = "";
		String lastMove = "";
		String gameResults = "";

		Game(int mode, int type, int player, int assist, int endAnim, int size, long seed) {
			this.size = size;
			stones = new int[size][size];
			marks = new int[size][size];
			ReversiSetting setting = new ReversiSetting();
			setting.setmMode(mode);
			setting.setmType(type);
			setting.setmPlayer(player);
			setting.setmAssist(assist);
			setting.setmEndAnim(endAnim);
			setting.setmMasuCnt(size);
			play.setR(new Random(seed));
			play.setmDelegate(new ReversiPlayDelegate(new FrontController()));
			play.setmSetting(setting);
			play.setmCallbacks(new CallbacksJson());
			play.reset();
			read();
		}

		void move(int y, int x) {
			play.setmCallbacks(new CallbacksJson());
			play.reversiPlay(y, x);
			turns++;
			read();
		}

		/** Carries out the events in the way the page does. */
		private void read() {
			List<FuncsJson> funcs = play.getmCallbacks().getFuncs();
			String before = "";
			for (FuncsJson event : funcs) {
				String text = event.getFunc() + "," + event.getParam1() + "," + event.getParam2() + "," + event.getParam3()
						+ "," + event.getParam4() + "," + event.getParam5();
				events++;
				hash = 31 * hash + text.hashCode();
				if (event.getFunc().equals("DrawSingle")) {
					int y = Integer.parseInt(event.getParam1());
					int x = Integer.parseInt(event.getParam2());
					stones[y][x] = Integer.parseInt(event.getParam3());
					marks[y][x] = Integer.parseInt(event.getParam4());
				} else if (event.getFunc().equals("ViewMsgDlg")) {
					last = event.getParam1() + ":" + event.getParam2();
					if (event.getParam2().endsWith("パスです。")) passes++;
					assertEquals("ゲーム終了".equals(event.getParam1()), "GameResult".equals(before));
				} else if (event.getFunc().equals("LastMove")) {
					lastMove = event.getParam1() + "," + event.getParam2();
				} else if (event.getFunc().equals("GameResult")) {
					gameResults += " (" + event.getParam1() + "," + event.getParam2() + "," + event.getParam3() + ")";
				}
				before = event.getFunc();
			}
		}

		Game playToEnd(long seed) {
			Random random = new Random(seed);
			while (play.getmReversi().getGameEndSts() == 0) {
				int color = play.getmCurColor();
				ReversiPoint point = play.getmReversi().getPoint(color, random.nextInt(play.getmReversi().getPointCnt(color)));
				move(point.getY(), point.getX());
			}
			return this;
		}

		/** The squares that the page marks as legal, as row and column digits. */
		String marked() {
			TreeSet<String> squares = new TreeSet<String>();
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					if (marks[y][x] != 0) squares.add("" + y + x);
				}
			}
			return squares.toString();
		}

		int shown(int color) {
			int count = 0;
			for (int[] row : stones) {
				for (int stone : row) {
					if (stone == color) count++;
				}
			}
			return count;
		}

		String result() {
			return turns + " turns, " + passes + " passes, " + events + " events, " + shown(BLACK) + "-" + shown(WHITE)
					+ ", hash " + hash + ", " + last;
		}

		/** The square of the last move, or -1,-1, and each GameResult as winner, player and level. */
		String end() {
			return lastMove + gameResults;
		}

		String lastPlayed() {
			ReversiPoint point = play.getmReversi().getHistory(play.getmReversi().getHistoryCnt() - 1).getPoint();
			return point.getY() + "," + point.getX();
		}
	}

	@Test
	void easyCpu() {
		Game game = new Game(CPU, ReversiConst.DEF_TYPE_EASY, BLACK, 1, 1, 8, 4).playToEnd(4);
		assertEquals("29 turns, 2 passes, 4809 events, 24-40, hash -1231635976, "
				+ "ゲーム終了:プレイヤー1 = 24 プレイヤー2 = 40あなたの負けです。", game.result());
		assertEquals("-1,-1 (2,1,0)", game.end());
	}

	@Test
	void normalCpuWithoutEndAnimation() {
		Game game = new Game(CPU, ReversiConst.DEF_TYPE_NOR, BLACK, 1, 0, 8, 4).playToEnd(4);
		assertEquals("32 turns, 4 passes, 4904 events, 37-27, hash -889013740, "
				+ "ゲーム終了:プレイヤー1 = 37 プレイヤー2 = 27あなたの勝ちです。", game.result());
		assertEquals(game.lastPlayed() + " (1,1,1)", game.end());
	}

	@Test
	void normalCpuPlaysFirst() {
		Game game = new Game(CPU, ReversiConst.DEF_TYPE_NOR, WHITE, 1, 1, 6, 2).playToEnd(2);
		assertEquals("15 turns, 1 passes, 1613 events, 29-7, hash -1069941376, "
				+ "ゲーム終了:プレイヤー1 = 29 プレイヤー2 = 7あなたの負けです。", game.result());
		assertEquals("-1,-1 (1,2,1)", game.end());
	}

	@Test
	void hardCpuTakesEveryStone() {
		Game game = new Game(CPU, ReversiConst.DEF_TYPE_HARD, BLACK, 1, 1, 8, 6).playToEnd(6);
		assertEquals("17 turns, 10 passes, 3545 events, 0-48, hash -45200843, "
				+ "ゲーム終了:プレイヤー1 = 0 プレイヤー2 = 48あなたの負けです。", game.result());
		assertEquals("-1,-1 (2,1,2)", game.end());
	}

	@Test
	void hardCpuPlaysFirstWithoutAssist() {
		Game game = new Game(CPU, ReversiConst.DEF_TYPE_HARD, WHITE, 0, 1, 6, 6).playToEnd(6);
		assertEquals("15 turns, 1 passes, 495 events, 17-19, hash -476998223, "
				+ "ゲーム終了:プレイヤー1 = 17 プレイヤー2 = 19あなたの勝ちです。", game.result());
		assertEquals("-1,-1 (2,2,2)", game.end());
	}

	@Test
	void hardCpuOnLargeBoard() {
		Game game = new Game(CPU, ReversiConst.DEF_TYPE_HARD, BLACK, 1, 0, 10, 1).playToEnd(1);
		assertEquals("44 turns, 8 passes, 10950 events, 22-78, hash -541280634, "
				+ "ゲーム終了:プレイヤー1 = 22 プレイヤー2 = 78あなたの負けです。", game.result());
		assertEquals(game.lastPlayed() + " (2,1,2)", game.end());
	}

	@Test
	void twoPlayersWithoutPass() {
		Game game = new Game(TWO, ReversiConst.DEF_TYPE_HARD, BLACK, 1, 1, 8, 4).playToEnd(4);
		assertEquals("60 turns, 0 passes, 9045 events, 33-31, hash -1717080, "
				+ "ゲーム終了:プレイヤー1 = 33 プレイヤー2 = 31プレイヤー1の勝ちです。", game.result());
		assertEquals("-1,-1 (1,0,0)", game.end());
	}

	@Test
	void twoPlayersPassWithoutAssist() {
		Game game = new Game(TWO, ReversiConst.DEF_TYPE_HARD, BLACK, 0, 1, 6, 1).playToEnd(1);
		assertEquals("32 turns, 1 passes, 776 events, 29-7, hash -1521163547, "
				+ "ゲーム終了:プレイヤー1 = 29 プレイヤー2 = 7プレイヤー1の勝ちです。", game.result());
		assertEquals("-1,-1 (1,0,0)", game.end());
	}

	@Test
	void twoPlayersDraw() {
		Game game = new Game(TWO, ReversiConst.DEF_TYPE_EASY, BLACK, 1, 0, 6, 5).playToEnd(5);
		assertEquals("32 turns, 0 passes, 2900 events, 18-18, hash 1789529478, "
				+ "ゲーム終了:プレイヤー1 = 18 プレイヤー2 = 18引き分けです。", game.result());
		assertEquals(game.lastPlayed() + " (0,0,0)", game.end());
	}

	@Test
	void theOpeningOfTheCpuIsTheLastMove() {
		Game game = new Game(CPU, ReversiConst.DEF_TYPE_NOR, WHITE, 1, 1, 8, 2);
		assertEquals(1, game.play.getmReversi().getHistoryCnt());
		assertEquals(game.lastPlayed(), game.end());
		assertEquals("-1,-1", new Game(CPU, ReversiConst.DEF_TYPE_NOR, BLACK, 1, 1, 8, 2).end());
	}

	/** Black has no move after the eighth stone, so white moves twice. */
	private static Game untilPass(int assist) {
		Game game = new Game(TWO, ReversiConst.DEF_TYPE_HARD, BLACK, assist, 0, 6, 1);
		int[][] moves = { { 3, 1 }, { 4, 3 }, { 5, 4 }, { 5, 3 }, { 4, 4 }, { 4, 5 }, { 2, 4 }, { 5, 5 } };
		for (int[] move : moves) game.move(move[0], move[1]);
		assertEquals(":プレイヤー1はパスです。", game.last);
		assertEquals(WHITE, game.play.getmCurColor());
		return game;
	}

	@Test
	void passOfTwoPlayersMarksTheNextMoves() {
		assertEquals("[11, 13, 21]", untilPass(1).marked());
	}

	@Test
	void passWithoutAssistMarksNothing() {
		assertEquals("[]", untilPass(0).marked());
	}
}
