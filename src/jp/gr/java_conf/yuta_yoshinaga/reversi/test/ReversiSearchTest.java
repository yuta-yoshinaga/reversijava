package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSearch;

/** 探索の予算と返す手を確かめる。 */
class ReversiSearchTest {
	@Test
	void returnsMovesEvenWithTheSmallestBudget() {
		int[] board = new int[64];
		board[27] = ReversiConst.REVERSI_STS_WHITE;
		board[28] = ReversiConst.REVERSI_STS_BLACK;
		board[35] = ReversiConst.REVERSI_STS_BLACK;
		board[36] = ReversiConst.REVERSI_STS_WHITE;
		int[] moves = {20, 29, 34, 43};
		assertTrue(new ReversiSearch(board, 8, 1).best(moves, ReversiConst.REVERSI_STS_BLACK).length > 0);
	}

	@Test
	void returnsAllEqualOpeningMoves() {
		int[] board = new int[64];
		board[27] = ReversiConst.REVERSI_STS_WHITE;
		board[28] = ReversiConst.REVERSI_STS_BLACK;
		board[35] = ReversiConst.REVERSI_STS_BLACK;
		board[36] = ReversiConst.REVERSI_STS_WHITE;
		assertEquals(4, new ReversiSearch(board, 8, 100_000).best(new int[] {20, 29, 34, 43}, 1).length);
	}

	@Test
	void computesMoveAndLevelBudgets() {
		assertEquals(300_000, ReversiSearch.cpuBudget(0));
		int total = 0;
		for (int move = 0; move < 400; move++) total += ReversiSearch.cpuBudget(move);
		assertTrue(total <= 600_000);
		assertEquals(6_400, ReversiSearch.levelBudget(ReversiConst.DEF_TYPE_FAIR, 8, 300_000));
		assertEquals(1_000, ReversiSearch.levelBudget(ReversiConst.DEF_TYPE_FAIR, 16, 1_000));
		assertEquals(300_000, ReversiSearch.levelBudget(ReversiConst.DEF_TYPE_HARD, 8, 300_000));
	}
}
