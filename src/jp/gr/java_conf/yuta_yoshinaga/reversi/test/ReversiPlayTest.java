////////////////////////////////////////////////////////////////////////////////
///	@file			ReversiPlayTest.java
///	@brief			リバーシプレイテストクラス実装ファイル
///	@author			Yuta Yoshinaga
///	@date			2018.04.01
///	$Version:		$
///	$Revision:		$
///
/// (c) 2018 Yuta Yoshinaga.
///
/// Released under the MIT License. See the LICENSE file for details.
///
////////////////////////////////////////////////////////////////////////////////

package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;

import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.model.Reversi;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlayDelegate;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPoint;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;

////////////////////////////////////////////////////////////////////////////////
///	@class		ReversiPlayTest
///	@brief		リバーシプレイテストクラス
///
////////////////////////////////////////////////////////////////////////////////
class ReversiPlayTest extends ReversiPlay
{

	@Test
	void testGetmReversi() {
		Reversi tgt = this.getmReversi();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmReversi() {
		this.setmReversi(new Reversi());
		Reversi tgt = this.getmReversi();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmSetting() {
		ReversiSetting tgt = this.getmSetting();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmSetting() {
		this.setmSetting(new ReversiSetting());
		ReversiSetting tgt = this.getmSetting();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmCurColor() {
		int tgt = this.getmCurColor();
		boolean flag = false;
		if(tgt == 0)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmCurColor() {
		this.setmCurColor(ReversiConst.REVERSI_STS_WHITE);
		int tgt = this.getmCurColor();
		boolean flag = false;
		if(tgt == ReversiConst.REVERSI_STS_WHITE)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmCpu() {
		ReversiPoint[] tgt = this.getmCpu();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmCpu() {
		this.setmCpu(new ReversiPoint[8*8]);
		ReversiPoint[] tgt = this.getmCpu();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmEdge() {
		ReversiPoint[] tgt = this.getmEdge();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmEdge() {
		this.setmEdge(new ReversiPoint[8*8]);
		ReversiPoint[] tgt = this.getmEdge();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmPassEnaB() {
		int tgt = this.getmPassEnaB();
		boolean flag = false;
		if(tgt == 0)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmPassEnaB() {
		this.setmPassEnaB(1);
		int tgt = this.getmPassEnaB();
		boolean flag = false;
		if(tgt == 1)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmPassEnaW() {
		int tgt = this.getmPassEnaW();
		boolean flag = false;
		if(tgt == 0)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmPassEnaW() {
		this.setmPassEnaW(1);
		int tgt = this.getmPassEnaW();
		boolean flag = false;
		if(tgt == 1)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmGameEndSts() {
		int tgt = this.getmGameEndSts();
		boolean flag = false;
		if(tgt == 0)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmGameEndSts() {
		this.setmGameEndSts(1);
		int tgt = this.getmGameEndSts();
		boolean flag = false;
		if(tgt == 1)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmPlayLock() {
		int tgt = this.getmPlayLock();
		boolean flag = false;
		if(tgt == 0)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmPlayLock() {
		this.setmPlayLock(1);
		int tgt = this.getmPlayLock();
		boolean flag = false;
		if(tgt == 1)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetR() {
		Random tgt = this.getR();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetR() {
		this.setR(new Random());
		Random tgt = this.getR();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testGetmDelegate() {
		ReversiPlayDelegate tgt = this.getmDelegate();
		boolean flag = false;
		if(tgt == null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testSetmDelegate() {
//		this.setmDelegate(new ReversiPlayDelegate());
		ReversiPlayDelegate tgt = this.getmDelegate();
		boolean flag = false;
		if(tgt == null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testReversiPlay() {
		ReversiPlay tgt = new ReversiPlay();
		boolean flag = false;
		if(tgt != null)	flag = true;
		assertTrue(flag);
	}

	@Test
	void testReversiPlay1() {
		this.reversiPlay(0,0);
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testReversiPlaySub() {
		this.reversiPlaySub(0,0);
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testReversiPlayEnd() {
		this.reversiPlayEnd();
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testReversiPlayPass() {
		this.reversiPlayPass(ReversiConst.REVERSI_STS_BLACK);
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testReversiPlayCpu() {
		this.reversiPlayCpu(ReversiConst.REVERSI_STS_BLACK,0);
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testDrawUpdate() {
		this.drawUpdate(ReversiConst.DEF_ASSIST_ON);
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testDrawUpdateForcibly() {
		this.drawUpdateForcibly(ReversiConst.DEF_ASSIST_ON);
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testReset() {
		this.reset();
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testGameEndAnimExec() {
		this.gameEndAnimExec();
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testSendDrawMsg() {
		this.sendDrawMsg(0,0);
		boolean flag = true;
		assertTrue(flag);
	}

	@Test
	void testSendDrawInfoMsg() {
		this.sendDrawInfoMsg(0,0);
		boolean flag = true;
		assertTrue(flag);
	}

	/** Checks end animation intervals for each speed and board size. */
	@Test
	void endDrawIntervalsUseServerSpeedAndBoardSize() {
		int[][] expected = { { 27, 83, 166 }, { 15, 46, 93 }, { 3, 11, 23 } };
		int[] sizes = { 6, 8, 16 };
		for (int sizeIndex = 0; sizeIndex < sizes.length; sizeIndex++) {
			for (int speed = 0; speed < 3; speed++) {
				ReversiPlay play = new ReversiPlay();
				ReversiSetting setting = new ReversiSetting();
				setting.setmMasuCnt(sizes[sizeIndex]);
				setting.setmGameSpd(speed);
				setting.setmEndDrawInterVal(9999);
				play.setmSetting(setting);
				play.reset();
				assertEquals(expected[sizeIndex][speed], setting.getmEndDrawInterVal());
			}
		}
	}

	/** Checks speed changes keep the current board and turn. */
	@Test
	void continueGameChangesSpeedWithoutChangingBoardOrTurn() {
		ReversiPlay play = new ReversiPlay();
		ReversiSetting initial = new ReversiSetting();
		initial.setmMode(ReversiConst.DEF_MODE_TWO);
		initial.setmMasuCnt(6);
		play.setmSetting(initial);
		play.reset();
		play.reversiPlay(1, 3);
		int turn = play.getmCurColor();
		int[][] board = new int[6][6];
		for (int y = 0; y < 6; y++) for (int x = 0; x < 6; x++) board[y][x] = play.getmReversi().getMasuSts(y, x);
		ReversiSetting changed = new ReversiSetting();
		changed.setmMode(ReversiConst.DEF_MODE_TWO);
		changed.setmMasuCnt(6);
		changed.setmGameSpd(ReversiConst.DEF_GAME_SPD_MID);
		assertEquals(true, play.continueGame(changed));
		assertEquals(turn, play.getmCurColor());
		assertEquals(83, changed.getmEndDrawInterVal());
		for (int y = 0; y < 6; y++) for (int x = 0; x < 6; x++) assertEquals(board[y][x], play.getmReversi().getMasuSts(y, x));
		play.setmGameEndSts(1);
		assertEquals(true, play.ended());
		assertEquals(false, play.continueGame(changed));
	}

}
