# RaceAssist

[![Check pull request](https://github.com/morinoparty/RaceAssist-core/actions/workflows/check_pull_request.yml/badge.svg)](https://github.com/morinoparty/RaceAssist-core/actions/workflows/check_pull_request.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

Minecraft（Paper）上で競馬をはじめとする各種レースを運営できるプラグインです。

[![RaceAssist デモ動画](https://i.ytimg.com/vi/JR7l4XLi_Qs/hqdefault.jpg)](https://www.youtube.com/watch?v=JR7l4XLi_Qs)

## 機能

- **コース登録とレース運営**: 管理者が閉じた非交差周回コースの内周・外周境界（`place`）を登録し、レースの作成およびスタッフ・騎手（参加者）の登録を行います。各走者のコース中心からの角度（`atan`）によりリアルタイムで順位を判定し、周回数をカウントして観客へ順位・フィニッシュを通知します。観客は観戦に参加・退出でき、レース結果と馬のデータが記録されます。
- **賭けと配当（Vault 連携）**: プレイヤーはゲーム内 GUI から出走者へ賭けることができます。配当は Vault 経済プラグインと連携し、設定可能なレートによるパリミュチュエル方式で算出・払い戻しされます。
- **コマンド**: メインコマンド `/ra` の配下に `place`、`race` / `setting`、`player`、`bet`、`audience`、`horse` などのサブコマンドを備えています。全コマンド一覧はドキュメントサイトを参照してください。
- **多言語翻訳**: プレイヤーのクライアント言語に応じて、メッセージ・GUI・`/ra help` の説明・コマンド補完のツールチップを表示します。`ja_JP` と `en_US` を同梱し、フォールバック言語は `config.json` の `translation.defaultLocale`（既定値 `ja_JP`）で指定します。管理者は `plugins/RaceAssist/translation/` に `<locale>.properties` を配置することで言語の上書き・追加が可能です。値は MiniMessage 形式で、プレースホルダーは `<player>` のような名前付きです（以前の `<arg:0>` 形式のファイルは読み込み時に警告します）。
- **HTTP API（MineAuth 連携・任意）**: [MineAuth](https://github.com/morinoparty/MineAuth) 1.0.3 が導入されている場合、`/api/v1/plugins/raceassist` 配下にエンドポイントをマウントします（MineAuth 未導入時は API のみ無効となり、プラグインは通常通り動作します）。
  - 公開 `GET`: `/places`, `/places/{placeId}`, `/races`, `/races/{raceId}`, `/races/{raceId}/odds`, `/races/{raceId}/result`, `/horses/{horseId}`
  - 認証必須: `GET /races/{raceId}/bets`（レースオーナーまたはスタッフ）, `POST /races/{raceId}/bets`（ログイン中プレイヤーとして投票）, `GET /me/bets`
- **推奨運用・既知の制限事項**:
  - 中心角（`atan`）で順位を算出するため、コースは交差のない閉じた周回形状である必要があります。
  - レースは開催ごとに `<レース名>-<回数>`（例: `derby-1`）の命名で新規作成してください。`/ra setting copy` を使うと、コピー元のレースのオーナーまたはスタッフが、レース設定を新しい ID にコピーできます。騎手（参加者）は空、オーナーとスタッフは実行者のみになります。賭けの単位と払い戻し率は引き継ぎますが、賭けの受付は停止、プールの残高は 0 になり、賭けそのものはコピーしません。

## ドキュメント

詳細なガイドおよびリファレンスは [ドキュメントサイト（Fumadocs）](https://race-assist.plugin.morino.party/) を参照してください。

- **introduction**: 概要・導入
- **administrator**: `commands` / `configuration` / `permissions` / `workflow`
- **developer**: `building` / `http-api` / `plugin-api`

## ダウンロードと署名検証

プラグイン JAR は [GitHub Releases](https://github.com/morinoparty/RaceAssist-core/releases) からダウンロードできます。リリース JAR は GitHub Attestations で署名されており、以下のコマンドで検証できます。

```bash
gh attestation verify <jar-file> --owner morinoparty
```

## モジュール

| モジュール | 内容 |
| --- | --- |
| `api` | 他プラグイン向けの公開 API |
| `common` | 共通コード・モデル |
| `paper` | Paper プラグイン実装（コマンド、リスナー、GUI、MineAuth ハンドラ） |
| `docs` | Fumadocs / TanStack Start ドキュメントサイト |

## 技術スタック

- Kotlin 2.5 / Java 25
- Paper API 26.x
- Incendo Cloud 2（コマンド）
- Koin（DI）
- MCCoroutine
- Exposed（デフォルト SQLite / MySQL）
- InventoryFramework（GUI）
- Adventure MiniMessage
- kotlinx.serialization
- Vault API
- MineAuth API

## 動作要件

### サーバー要件

- Paper 26.x
- Java 25
- Vault および Vault 対応経済プラグイン（賭け機能を使用する場合に必要）
- MineAuth 1.0.3（任意。HTTP API を使用する場合に必要。MineAuth 本体の動作には LuckPerms が必要）
- 初回起動時のインターネット接続（Paper がライブラリをダウンロードするため）

### 開発要件

- Java 25
- Gradle Wrapper（リポジトリ同梱）
- Node.js 26+ および pnpm 10+（ドキュメントのビルド・開発時）

## ビルド・テスト

```bash
# ビルド（出力先: paper/build/libs/paper-*-all.jar）
./gradlew build

# テストサーバーの起動（run-paper）
./gradlew :paper:runServer

# ドキュメント開発サーバーの起動
cd docs && pnpm install && pnpm dev
```

## ライセンス

GPL-3.0 ライセンスの下で公開されています。詳細は [LICENSE](LICENSE) を参照してください。
