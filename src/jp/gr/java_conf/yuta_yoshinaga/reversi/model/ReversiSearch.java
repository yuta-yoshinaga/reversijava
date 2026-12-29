package jp.gr.java_conf.yuta_yoshinaga.reversi.model;

/// @brief リバーシの先読み探索。
public class ReversiSearch {
	/// @brief 盤面上の探索方向。
	/// @brief 探索方向。
	private final int[] steps;
	/// @brief 標準レベルの探索予算。
	private static final int SEARCH_BUDGET = 300_000;
	/// @brief やや強いレベルのマスごとの予算。
	private static final int FAIR_BUDGET_PER_SQUARE = 100;
	/// @brief 評価値の上限。
	private static final int INFINITY = 1 << 30;
	/// @brief 終局時の石差の評価値。
	private static final int STONE_VALUE = 100_000;
	/// @brief 盤の一辺。
	private final int size;
	/// @brief 番兵を含む盤の幅。
	private final int width;
	/// @brief 番兵を含む盤面。
	private final int[] board;
	/// @brief 探索するマスの順序。
	private final int[] squares;
	/// @brief マスの位置評価。
	private final int[] values;
	/// @brief 近い角の位置。
	private final int[] corners;
	/// @brief 反転した石の位置。
	private final int[] flipped;
	/// @brief 反転履歴の数。
	private int flipCount;
	/// @brief 残り探索予算。
	private int budget;
	/// @brief 予算切れの有無。
	private boolean exhausted;

	/// @brief 探索盤を作る。
	/// @param[in] board 行順の盤面
	/// @param[in] size 盤の一辺
	/// @param[in] budget 探索予算
	public ReversiSearch(int[] board, int size, int budget) {
		this.size = size;
		this.width = size + 2;
		this.steps = new int[] {-width - 1, -width, -width + 1, -1, 1, width - 1, width, width + 1};
		this.budget = budget;
		this.board = new int[width * width];
		this.squares = new int[size * size];
		this.values = new int[size * size];
		this.corners = new int[size * size];
		this.flipped = new int[size * size * size];
		for (int i = 0; i < this.board.length; i++) {
			this.board[i] = -1;
		}
		for (int i = 0; i < board.length; i++) {
			int y = i / size, x = i % size, at = at(y, x);
			this.board[at] = board[i];
			squares[i] = at;
			int dy = Math.min(y, size - 1 - y), dx = Math.min(x, size - 1 - x);
			int near = Math.min(dy, dx), far = Math.max(dy, dx);
			if (far == 0) {
				values[i] = 100;
			}
			else if (far == 1) {
				values[i] = near == 1 ? -50 : -25;
				corners[i] = at(y > dy ? size - 1 : 0, x > dx ? size - 1 : 0);
			} else if (near == 0) {
				values[i] = 8;
			}
			else if (near == 1) {
				values[i] = -2;
			}
			else values[i] = 1;
		}
		for (int i = 1; i < squares.length; i++) {
			int at = squares[i], value = values[i], corner = corners[i], j = i;
			while (j > 0 && values[j - 1] < value) {
				squares[j] = squares[j - 1]; values[j] = values[j - 1]; corners[j] = corners[j - 1]; j--;
			}
			squares[j] = at; values[j] = value; corners[j] = corner;
		}
	}

	/// @brief 最良の手を盤面インデックスで返す。
	/// @param[in] squares 合法手の y*size+x
	/// @param[in] color 手番の色
	/// @return 同じ評価の最良手
	public int[] best(int[] squares, int color) {
		int empty = 0;
		for (int i = 0; i < this.squares.length; i++) {
			if (board[this.squares[i]] == 0) {
				empty++;
			}
		}
		int[] order = new int[squares.length], best = new int[squares.length], equal = new int[squares.length];
		for (int i = 0; i < order.length; i++) {
			order[i] = i;
		}
		int bestCount = 0;
		int[] previousOrder = new int[order.length];
		for (int depth = 0; depth < empty; depth++) {
			int count = 0, value = -INFINITY;
			for (int oi = 0; oi < order.length; oi++) {
				int index = order[oi], at = at(squares[index] / size, squares[index] % size), mark = flipCount;
				play(at, color);
				int v = -search(3 - color, depth, -INFINITY, -(value - 1));
				undo(at, color, mark);
				if (exhausted && depth > 0) {
					return copy(best, bestCount, squares);
				}
				if (v > value) {
					value = v;
					count = 0;
				}
				if (v == value) {
					equal[count++] = index;
				}
			}
			bestCount = count;
			for (int i = 0; i < count; i++) {
				best[i] = equal[i];
			}
			System.arraycopy(order, 0, previousOrder, 0, order.length);
			int n = 0;
			for (int i = 0; i < count; i++) {
				order[n++] = best[i];
			}
			for (int i = 0; i < previousOrder.length; i++) {
				int candidate = previousOrder[i];
				boolean found = false;
				for (int j = 0; j < count; j++) {
					if (candidate == best[j]) {
						found = true;
						break;
					}
				}
				if (!found) {
					order[n++] = candidate;
				}
			}
			if (exhausted) {
				break;
			}
		}
		return copy(best, bestCount, squares);
	}

	/// @brief CPU の返答内の手数に応じた予算を返す。
	/// @param[in] move 返答内の手数
	/// @return 探索予算
	public static int cpuBudget(int move) {
		return SEARCH_BUDGET >> Math.min(move, 30);
	}

	/// @brief レベルと盤面サイズに応じた予算を返す。
	/// @param[in] level CPU レベル
	/// @param[in] size 盤の一辺
	/// @param[in] budget 利用可能な予算
	/// @return レベル用予算
	public static int levelBudget(int level, int size, int budget) {
		return level == ReversiConst.DEF_TYPE_FAIR ? Math.min(budget, FAIR_BUDGET_PER_SQUARE * size * size) : budget;
	}

	/// @brief 最良手のインデックスを盤面位置に変換する。
	/// @param[in] best 最良手のインデックス
	/// @param[in] count 最良手の数
	/// @param[in] moves 合法手の盤面位置
	/// @return 最良手の盤面位置
	private int[] copy(int[] best, int count, int[] moves) {
		int[] result = new int[count];
		for (int i = 0; i < count; i++) {
			result[i] = moves[best[i]];
		}
		return result;
	}
	/// @brief 盤面座標を番兵付きの位置に変換する。
	/// @param[in] y 縦座標
	/// @param[in] x 横座標
	/// @return 番兵付きの位置
	private int at(int y, int x) { return (y + 1) * width + x + 1; }
	/// @brief 手番の評価を探索する。
	/// @param[in] color 手番の色
	/// @param[in] depth 残り深さ
	/// @param[in] alpha 下限
	/// @param[in] beta 上限
	/// @return 評価値
	private int search(int color, int depth, int alpha, int beta) {
		if (depth == 0) {
			return estimate(color);
		}
		spend();
		if (exhausted) {
			return 0;
		}
		int value = -INFINITY; boolean moved = false;
		for (int i = 0; i < squares.length; i++) {
			int at = squares[i], mark = flipCount;
			if (board[at] != 0 || !play(at, color)) {
				continue;
			}
			moved = true; value = Math.max(value, -search(3 - color, depth - 1, -beta, -alpha)); undo(at, color, mark);
			if (exhausted) {
				return 0;
			}
			alpha = Math.max(alpha, value);
			if (alpha >= beta) {
				break;
			}
		}
		if (moved) {
			return value;
		}
		if (canMove(3 - color)) {
			return -search(3 - color, depth, -beta, -alpha);
		}
		return stones(color) * STONE_VALUE;
	}
	/// @brief 探索予算を消費する。
	/// @return なし
	private void spend() {
		budget -= squares.length;
		exhausted |= budget < 0;
	}
	/// @brief 盤面を評価する。
	/// @param[in] color 評価する色
	/// @return 評価値
	private int estimate(int color) {
		spend(); int value = 0, own = 0, other = 0;
		for (int i = 0; i < squares.length; i++) {
			int at = squares[i];
			if (board[at] == 0) {
				if (legal(at, color)) {
					own++;
				}
				if (legal(at, 3 - color)) {
					other++;
				}
			} else if (board[at] == color) {
				value += corners[i] != 0 && board[corners[i]] != 0 ? 8 : values[i];
			} else {
				value -= corners[i] != 0 && board[corners[i]] != 0 ? 8 : values[i];
			}
		}
		if (own == 0 && other == 0) {
			return stones(color) * STONE_VALUE;
		}
		return value + 6 * (own - other);
	}
	/// @brief 色ごとの石差を数える。
	/// @param[in] color 数える色
	/// @return 石差
	private int stones(int color) {
		int n = 0;
		for (int at : squares) {
			if (board[at] != 0) {
				n += board[at] == color ? 1 : -1;
			}
		}
		return n;
	}
	/// @brief 合法手があるか調べる。
	/// @param[in] color 手番の色
	/// @return 合法手の有無
	private boolean canMove(int color) {
		for (int at : squares) {
			if (board[at] == 0 && legal(at, color)) {
				return true;
			}
		}
		return false;
	}
	/// @brief 指定位置に合法手があるか調べる。
	/// @param[in] at 番兵付きの位置
	/// @param[in] color 手番の色
	/// @return 合法手かどうか
	private boolean legal(int at, int color) {
		for (int step : steps) {
			int i = at + step;
			if (board[i] != 3 - color) {
				continue;
			}
			while (board[i] == 3 - color) {
				i += step;
			}
			if (board[i] == color) {
				return true;
			}
		}
		return false;
	}
	/// @brief 指定位置に石を置いて反転する。
	/// @param[in] at 番兵付きの位置
	/// @param[in] color 手番の色
	/// @return 反転が発生したか
	private boolean play(int at, int color) {
		int mark = flipCount;
		int other = 3 - color;
		for (int step : steps) {
			int i = at + step;
			while (board[i] == other) {
				i += step;
			}
			if (board[i] != color) {
				continue;
			}
			for (i -= step; i != at; i -= step) {
				board[i] = color;
				flipped[flipCount++] = i;
			}
		}
		if (flipCount == mark) {
			return false;
		}
		board[at] = color;
		return true;
	}
	/// @brief 着手と反転を取り消す。
	/// @param[in] at 番兵付きの位置
	/// @param[in] color 手番の色
	/// @param[in] mark 反転履歴の開始位置
	/// @return なし
	private void undo(int at, int color, int mark) {
		while (flipCount > mark) {
			board[flipped[--flipCount]] = 3 - color;
		}
		board[at] = 0;
	}
}
