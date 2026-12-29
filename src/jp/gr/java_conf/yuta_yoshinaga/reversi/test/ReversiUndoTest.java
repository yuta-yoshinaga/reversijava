package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.FrontController;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.CallbacksJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.FuncsJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlayDelegate;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;

/** Checks undo and move list behavior. */
class ReversiUndoTest {
	private static final int BLACK = ReversiConst.REVERSI_STS_BLACK;
	private static final int WHITE = ReversiConst.REVERSI_STS_WHITE;

	private ReversiPlay game(int mode, int player, long seed) {
		return game(mode, player, seed, 8);
	}

	private ReversiPlay game(int mode, int player, long seed, int size) {
		ReversiPlay play = new ReversiPlay();
		ReversiSetting setting = new ReversiSetting();
		setting.setmMode(mode);
		setting.setmPlayer(player);
		setting.setmType(ReversiConst.DEF_TYPE_NOR);
		setting.setmMasuCnt(size);
		setting.setmAssist(0);
		setting.setmEndAnim(0);
		play.setR(new Random(seed));
		play.setmSetting(setting);
		play.setmDelegate(new ReversiPlayDelegate(new FrontController()));
		play.setmCallbacks(new CallbacksJson());
		play.reset();
		return play;
	}

	private int[] firstLegal(ReversiPlay play) {
		int color = play.getmCurColor();
		for (int y = 0; y < play.getmSetting().getmMasuCnt(); y++) {
			for (int x = 0; x < play.getmSetting().getmMasuCnt(); x++) {
				if (play.getmReversi().getMasuStsEna(color, y, x) != 0) return new int[] { y, x };
			}
		}
		throw new AssertionError("no legal move");
	}

	private String board(ReversiPlay play) {
		StringBuilder value = new StringBuilder();
		for (int y = 0; y < play.getmSetting().getmMasuCnt(); y++) {
			for (int x = 0; x < play.getmSetting().getmMasuCnt(); x++) value.append(play.getmReversi().getMasuSts(y, x));
		}
		return value.toString();
	}

	private String legal(ReversiPlay play) {
		StringBuilder value = new StringBuilder();
		for (int y = 0; y < play.getmSetting().getmMasuCnt(); y++) {
			for (int x = 0; x < play.getmSetting().getmMasuCnt(); x++) {
				if (play.getmReversi().getMasuStsEna(play.getmCurColor(), y, x) != 0) value.append(y).append(',').append(x).append(';');
			}
		}
		return value.toString();
	}

	private String history(ReversiPlay play) {
		StringBuilder value = new StringBuilder();
		for (int i = 0; i < play.getmReversi().getHistoryCnt(); i++) {
			var move = play.getmReversi().getHistory(i);
			if (value.length() > 0) value.append(' ');
			value.append(move.getColor()).append((char) ('a' + move.getPoint().getX())).append(move.getPoint().getY() + 1);
		}
		return value.toString();
	}

	private List<FuncsJson> funcs(ReversiPlay play) {
		return play.getmCallbacks().getFuncs();
	}

	/** The parameter of the last event with this name. */
	private String event(ReversiPlay play, String name, int param) {
		FuncsJson last = funcs(play).stream().filter(f -> name.equals(f.getFunc())).reduce((a, b) -> b).orElseThrow();
		return switch (param) {
		case 1 -> last.getParam1();
		case 2 -> last.getParam2();
		default -> last.getParam3();
		};
	}

	@Test
	void twoPlayerUndoRestoresEarlierBoardAndTurn() {
		ReversiPlay play = game(ReversiConst.DEF_MODE_TWO, BLACK, 3);
		List<String> boards = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		List<String> legalMoves = new ArrayList<>();
		List<Integer> counts = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			boards.add(board(play));
			colors.add(play.getmCurColor());
			legalMoves.add(legal(play));
			counts.add(play.getmReversi().getHistoryCnt());
			int[] move = firstLegal(play);
			play.play(move[0], move[1]);
			play.setmCallbacks(new CallbacksJson());
		}
		for (int i = 4; i >= 0; i--) {
			play.undo();
			assertEquals(boards.get(i), board(play));
			assertEquals(colors.get(i), play.getmCurColor());
			assertEquals(legalMoves.get(i), legal(play));
			assertEquals(counts.get(i), play.getmReversi().getHistoryCnt());
		}
		assertEquals("", event(play, "Moves", 2));
		String initial = board(play);
		play.undo();
		assertEquals(initial, board(play));
		assertTrue(play.undone());
	}

	@Test
	void undoBeforeAndAfterPassReplaysTheSameMove() {
		ReversiPlay play = game(ReversiConst.DEF_MODE_TWO, BLACK, 2, 6);
		int[][] moves = { { 3, 1 }, { 4, 3 }, { 5, 4 }, { 5, 3 }, { 4, 4 }, { 4, 5 }, { 2, 4 }, { 5, 5 } };
		for (int[] move : moves) play.play(move[0], move[1]);
		String after = board(play);
		int turn = play.getmCurColor();
		play.undo();
		play.play(moves[7][0], moves[7][1]);
		assertEquals(after, board(play));
		assertEquals(turn, play.getmCurColor());
	}

	@Test
	void cpuUndoReturnsToPlayersTurnAndDoesNotUndoOpeningCpuMove() {
		ReversiPlay play = game(ReversiConst.DEF_MODE_ONE, BLACK, 19);
		List<String> beforePlayerMoves = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			beforePlayerMoves.add(history(play));
			int[] move = firstLegal(play);
			play.play(move[0], move[1]);
			assertEquals(BLACK, play.getmCurColor());
			assertTrue(play.getmReversi().getHistoryCnt() > 0);
			play.setmCallbacks(new CallbacksJson());
		}
		for (int i = beforePlayerMoves.size() - 1; i >= 0; i--) {
			play.undo();
			assertEquals(beforePlayerMoves.get(i), history(play));
			assertEquals(BLACK, play.getmCurColor());
			assertTrue(play.undone());
		}

		ReversiPlay whitePlayer = game(ReversiConst.DEF_MODE_ONE, WHITE, 19);
		String opening = history(whitePlayer);
		whitePlayer.undo();
		assertEquals(opening, history(whitePlayer));
		assertFalse(whitePlayer.undone());
	}

	@Test
	void undoneCpuGameDoesNotCountResultAndResetClearsFlag() {
		ReversiPlay play = game(ReversiConst.DEF_MODE_ONE, BLACK, 7);
		int[] first = firstLegal(play);
		play.play(first[0], first[1]);
		play.undo();
		assertTrue(play.undone());
		assertTrue(play.continueGame(play.getmSetting()));
		assertTrue(play.undone());
		while (play.getmReversi().getGameEndSts() == 0) {
			int[] move = firstLegal(play);
			play.reversiPlay(move[0], move[1]);
		}
		assertEquals("0", event(play, "GameResult", 2));
		assertEquals("0", event(play, "GameResult", 3));
		assertTrue(funcs(play).stream().anyMatch(f -> "ViewMsgDlg".equals(f.getFunc())
				&& f.getParam2().contains("待ったを使ったので")));
		String finished = board(play);
		play.setmCallbacks(new CallbacksJson());
		play.undo();
		assertEquals(finished, board(play));
		assertEquals(1, funcs(play).stream().filter(f -> "GameResult".equals(f.getFunc())).count());
		play.reset();
		assertFalse(play.undone());
	}

	@Test
	void movesEventUsesColorColumnAndOneBasedRow() {
		ReversiPlay play = game(ReversiConst.DEF_MODE_TWO, BLACK, 5);
		int[] move = firstLegal(play);
		play.play(move[0], move[1]);
		assertArrayEquals(new int[] { 2, 4 }, move);
		assertEquals("1e3", event(play, "Moves", 1));
		assertEquals("1", event(play, "Moves", 2));
	}

	@Test
	void everyUndoAgainstTheCpuTakesBackOneMoveOfThePlayer() {
		int cpuMovedTwice = 0;
		for (long seed = 1; seed <= 6; seed++) {
			ReversiPlay play = game(ReversiConst.DEF_MODE_ONE, BLACK, seed);
			List<String> before = new ArrayList<>();
			while (true) {
				String moves = history(play);
				int[] move = firstLegal(play);
				play.play(move[0], move[1]);
				if (play.ended()) break;
				before.add(moves);
				if (history(play).substring(moves.length()).matches(".*2[a-h][1-8] 2.*")) cpuMovedTwice++;
			}
			play = replayed(seed, before.size());
			for (int i = before.size() - 1; i >= 0; i--) {
				play.undo();
				assertEquals(before.get(i), history(play), "seed " + seed);
				assertEquals(BLACK, play.getmCurColor());
			}
		}
		assertTrue(cpuMovedTwice > 0);
	}

	/** The same game again, stopped after the given number of the player's moves. */
	private ReversiPlay replayed(long seed, int moves) {
		ReversiPlay play = game(ReversiConst.DEF_MODE_ONE, BLACK, seed);
		for (int i = 0; i < moves; i++) {
			int[] move = firstLegal(play);
			play.play(move[0], move[1]);
		}
		return play;
	}
}
