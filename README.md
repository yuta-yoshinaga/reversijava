# ReversiJava

[![CI](https://github.com/yuta-yoshinaga/reversijava/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/yuta-yoshinaga/reversijava/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/yuta-yoshinaga/reversijava)](https://github.com/yuta-yoshinaga/reversijava/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

ブラウザで遊べるリバーシです。ルールの判定と CPU の思考は、Java で書いたサーバーが行います。

**[遊んでみる](https://reversijava.onrender.com/)**（しばらくアクセスがないとサーバーが止まるため、最初の表示に時間がかかることがあります。対局の途中なら、サーバーが止まっても続きから遊べます）

<img src="docs/images/board.png" alt="対局中の画面" width="480">

## できること

- CPU との対戦（弱い・普通・やや強い・強い、先手か後手を選択）と、1 台での二人対戦
- 6×6 から 16×16 までの盤
- 置ける場所と、裏返せる石の数の表示（アシストモード）
- キーボードでの操作。盤の上では矢印キーで動き、Enter で石を置きます
- ゲームの速さと、終了時のアニメーションの切り替え
- 石、マス、枠線の色と、17 種類のテーマの変更
- 最後に置かれた石の印
- 「待った」（二人対戦は 1 手、CPU との対局は自分の番まで戻ります）
- 棋譜の表示
- CPU の強さごとの戦績（ブラウザに保存されます。待ったを使った対局は数えません）

設定はブラウザに保存されます。色、テーマ、アシスト、ゲームの速さ、終了アニメーションは、対局を続けたまま変えられます。ほかの設定を変えると、新しい対局が始まります（対局中なら、先に確認します）。ページを再読み込みしても、続きから遊べます。

## 動かし方

Docker が必要です。Java や Maven を入れる必要はありません。

```sh
git clone https://github.com/yuta-yoshinaga/reversijava.git
cd reversijava
docker build -t reversijava .
docker run --rm -p 8080:8080 reversijava
```

<http://localhost:8080/> を開きます。初回はライブラリを取得するため、数分かかることがあります。

## 仕組み

ブラウザは、押されたマスの座標を `POST /FrontController` でサーバーに送ります。サーバーは石を置けるかを判定し、CPU の手まで進めて、描画の指示を JSON で返します。対局はサーバーのメモリ上のセッションに保存します。進行中の対局は cookie にも入れるので、サーバーが再起動しても続けられます。

Java 25 で書いたサーブレットを、Tomcat 10.1 で動かしています。

クラスの説明は [API ドキュメント](https://yuta-yoshinaga.github.io/reversijava/) で読めます。`develop` にマージするたびに更新されます。

| 場所 | 役割 |
|---|---|
| `src/.../reversi/controller/` | リクエストの解釈と、描画の指示の作成 |
| `src/.../reversi/model/` | リバーシのルール、対局の進行、CPU、設定 |
| `src/.../reversi/test/` | テスト |
| `WebContent/` | 画面（HTML、CSS、jQuery）。[reversigo](https://github.com/yuta-yoshinaga/reversigo) と共通で、直すときは reversigo 側を直します |
| `scripts/` | 開発用のコマンド |

## ほかの版

同じリバーシを、ほかの言語でも作っています。

[Go](https://github.com/yuta-yoshinaga/reversigo) ／ [Rust](https://github.com/yuta-yoshinaga/reversirust) ／ [Zig](https://github.com/yuta-yoshinaga/reversizig) ／ [Kotlin](https://github.com/yuta-yoshinaga/reversikotlin) ／ [Swift](https://github.com/yuta-yoshinaga/reversiswift) ／ [Haskell](https://github.com/yuta-yoshinaga/reversihaskell) ／ [Elixir](https://github.com/yuta-yoshinaga/reversielixir) ／ [Ruby](https://github.com/yuta-yoshinaga/reversiruby) ／ [PHP](https://github.com/yuta-yoshinaga/reversiphp) ／ [Python](https://github.com/yuta-yoshinaga/ReversiPython) ／ [Node.js](https://github.com/yuta-yoshinaga/reversinodejs) ／ [ASP.NET Core](https://github.com/yuta-yoshinaga/ReversiAspDotNetCore) ／ [Spring Boot](https://github.com/yuta-yoshinaga/reversispring) ／ [C](https://github.com/yuta-yoshinaga/reversic) ／ [C++](https://github.com/yuta-yoshinaga/reversicplusplus) ／ [D](https://github.com/yuta-yoshinaga/reversid) ／ [Objective-C](https://github.com/yuta-yoshinaga/reversiobjectivec) ／ [COBOL](https://github.com/yuta-yoshinaga/reversicobol)

4 色で遊ぶ版もあります。

[Java](https://github.com/yuta-yoshinaga/reversi4colorjava) ／ [PHP](https://github.com/yuta-yoshinaga/reversi4colorphp)

PC に入れて遊ぶアプリもあります。

2 色: [Electron（Windows・Mac・Linux）](https://github.com/yuta-yoshinaga/electron_reversi) ／ [WPF（Windows）](https://github.com/yuta-yoshinaga/reversiwpf) ／ [Windows Forms（Windows）](https://github.com/yuta-yoshinaga/reversiform)

4 色: [Electron（Windows・Mac・Linux）](https://github.com/yuta-yoshinaga/electron_reversi4color) ／ [WPF（Windows）](https://github.com/yuta-yoshinaga/reversi4colorwpf) ／ [Windows Forms（Windows）](https://github.com/yuta-yoshinaga/reversi4colorform)

## 開発

Docker のほかに、`jq` と Python 3 を使います。

| コマンド | 内容 |
|---|---|
| `scripts/test.sh` | テスト。`scripts/test.sh ReversiTest` のようにクラス名を渡すと、そのクラスだけを実行 |
| `scripts/check.sh` | Java 25 でのテストと、開発用フックのテストを並列で実行 |
| `scripts/smoke-image.sh reversijava` | 作ったイメージで対局できるかの確認 |
| `scripts/shared-page.sh check` | 画面が reversigo の版と一致するかの確認（ネットワークが必要） |

ほかのコマンドと開発の決まりは [CLAUDE.md](CLAUDE.md) にあります。変更は `develop` 向けの Pull Request で送ってください。

| ブランチ | 反映先 |
|---|---|
| `develop` | [API ドキュメント](https://yuta-yoshinaga.github.io/reversijava/) |
| `master` | [本番環境](https://reversijava.onrender.com/)。[Release](https://github.com/yuta-yoshinaga/reversijava/releases) も作られます |

画面の更新は自動で Pull Request になり、マージは人が行います。

## コントリビューション

コントリビューション歓迎です！手順は [CONTRIBUTING.md](CONTRIBUTING.md) を参照してください。

1. Fork する
2. `develop` からブランチを作る (`git switch -c feat/amazing-feature`)
3. コミットする (`git commit -m 'feat: add amazing feature'`)
4. push する (`git push origin feat/amazing-feature`)
5. `develop` へ Pull Request を送る

## ライセンス

[MIT](LICENSE)
