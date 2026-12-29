package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.FrontController;
import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.GameCookie;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.CallbacksJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlayDelegate;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;

/** Checks the text that keeps an unfinished game in the browser. */
class GameCookieTest {
	private static final int CPU = ReversiConst.DEF_MODE_ONE;
	private static final int TWO = ReversiConst.DEF_MODE_TWO;
	private static final int BLACK = ReversiConst.REVERSI_STS_BLACK;
	private static final int WHITE = ReversiConst.REVERSI_STS_WHITE;

	private static ReversiPlay start(int mode, int player, int size, long seed) {
		ReversiSetting setting = new ReversiSetting();
		setting.setmMode(mode);
		setting.setmType(ReversiConst.DEF_TYPE_NOR);
		setting.setmPlayer(player);
		setting.setmMasuCnt(size);
		setting.setmAssist(0);
		setting.setmGameSpd(2);
		setting.setmEndAnim(0);
		ReversiPlay play = new ReversiPlay();
		play.setR(new Random(seed));
		play.setmSetting(setting);
		play.setmDelegate(new ReversiPlayDelegate(new FrontController()));
		play.setmCallbacks(new CallbacksJson());
		play.reset();
		return play;
	}

	private static void playAny(ReversiPlay play, Random random) {
		var point = play.getmReversi().getPoint(play.getmCurColor(), random.nextInt(play.getmReversi().getPointCnt(play.getmCurColor())));
		play.setmCallbacks(new CallbacksJson());
		play.play(point.getY(), point.getX());
	}

	/** Everything that the rest of the game depends on. */
	private static String state(ReversiPlay play) {
		StringBuilder text = new StringBuilder();
		int size = play.getmSetting().getmMasuCnt();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				text.append(play.getmReversi().getMasuSts(y, x));
				for (int color : new int[] { BLACK, WHITE }) {
					text.append(play.getmReversi().getMasuStsEna(color, y, x)).append(play.getmReversi().getMasuStsCnt(color, y, x));
				}
			}
		}
		ReversiSetting s = play.getmSetting();
		return text + " turn " + play.getmCurColor() + " undone " + play.undone() + " ended " + play.ended() + " settings " + s.getmMode()
				+ s.getmType() + s.getmPlayer() + s.getmAssist() + s.getmGameSpd() + s.getmEndAnim() + " " + size + " intervals "
				+ s.getmPlayCpuInterVal() + " " + s.getmPlayDrawInterVal() + " " + s.getmEndDrawInterVal();
	}

	@Test
	void theFormatIsTheOneOfReversigo() {
		ReversiPlay play = start(TWO, BLACK, 6, 1);
		assertEquals("2.1.1.1.0.2.0.6.0.", GameCookie.encode(play));
		play.play(1, 3);
		play.play(1, 2);
		assertEquals("2.1.1.1.0.2.0.6.0.1312", GameCookie.encode(play));
		play.undo();
		assertEquals("2.1.1.1.0.2.0.6.1.13", GameCookie.encode(play));
	}

	@Test
	void everyPositionOfWholeGamesIsRestored() {
		int positions = 0;
		for (int[] game : new int[][] { { TWO, BLACK, 6 }, { TWO, BLACK, 8 }, { CPU, BLACK, 6 }, { CPU, WHITE, 8 }, { CPU, BLACK, 20 } }) {
			for (long seed = 1; seed <= (game[2] == 20 ? 1 : 4); seed++) {
				Random random = new Random(seed);
				ReversiPlay play = start(game[0], game[1], game[2], seed);
				while (!play.ended()) {
					ReversiPlay restored = GameCookie.decode(GameCookie.encode(play));
					assertEquals(state(play), state(restored));
					assertArrayEquals(play.moves(), restored.moves());
					positions++;
					playAny(play, random);
				}
			}
		}
		assertTrue(positions > 400, "positions " + positions);
	}

	@Test
	void aRestoredGameCanChangeToALargerBoard() {
		ReversiPlay play = GameCookie.decode("2.1.1.1.0.2.0.6.0.13");
		play.setmDelegate(new ReversiPlayDelegate(new FrontController()));
		play.setmCallbacks(new CallbacksJson());
		play.getmSetting().setmMasuCnt(20);
		play.reset();
		assertEquals(20, play.getmReversi().getmMasuCnt());
		assertEquals(state(start(TWO, BLACK, 20, 1)), state(play));
	}

	@Test
	void valuesThatAreNotAnUnfinishedGameAreRefused() {
		String lastPosition = finishedMoves();
		String[] values = {
				"", "2", "2.1.1.1.0.2.0.6.0", "2.1.1.1.0.2.0.6.0.13.", // fields
				"1.1.1.1.0.2.0.6.0.13", "3.1.1.1.0.2.0.6.0.13", // formats
				"2.x.1.1.0.2.0.6.0.13", "2..1.1.0.2.0.6.0.13", "2.-1.1.1.0.2.0.6.0.13", "2.1.99999999999.1.0.2.0.6.0.13", // numbers
				"2.2.1.1.0.2.0.6.0.13", "2.1.4.1.0.2.0.6.0.13", "2.1.1.0.0.2.0.6.0.13", "2.1.1.1.2.2.0.6.0.13", // settings
				"2.1.1.1.0.3.0.6.0.13", "2.1.1.1.0.2.2.6.0.13", "2.1.1.1.0.2.0.6.2.13",
				"2.1.1.1.0.2.0.4.0.", "2.1.1.1.0.2.0.22.0.", // board sizes
				"2.1.1.1.0.2.0.6.0.1", "2.1.1.1.0.2.0.6.0.1A", "2.1.1.1.0.2.0.6.0.1 ", // digits
				"2.1.1.1.0.2.0.6.0.zz", "2.1.1.1.0.2.0.6.0.60", "2.1.1.1.0.2.0.6.0.00", "2.1.1.1.0.2.0.6.0.1313", // squares
				"2.0.1.1.0.2.0.6.0.13", "2.0.1.2.0.2.0.6.0.", // the CPU is to move
				"2.1.1.1.0.2.0.6.0." + lastPosition, "2.1.1.1.0.2.0.6.0." + "13".repeat(500),
		};
		for (String value : values) assertThrows(IllegalArgumentException.class, () -> GameCookie.decode(value), value);
	}

	/** The moves of a whole game of two players on a 6x6 board. */
	private static String finishedMoves() {
		ReversiPlay play = start(TWO, BLACK, 6, 1);
		Random random = new Random(1);
		while (!play.ended()) playAny(play, random);
		StringBuilder moves = new StringBuilder();
		for (int[] move : play.moves()) moves.append(move[0]).append(move[1]);
		return moves.toString();
	}
}
