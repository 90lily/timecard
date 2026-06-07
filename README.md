# タイムカード（Android / Kotlin）

従業員IDとICカード（FeliCa／交通系ICカードなど）を連携させ、PaSoRi（Sony製USB接続FeliCaリーダー、RC-S380）で通勤・退勤を記録するAndroidアプリです。

## 機能
- 通所／帰宅の打刻（PaSoRiにICカードをかざすだけ）
- 利用者管理：従業員ID・氏名・カードIDの登録／削除（カードはリーダーで読み取り自動取得）
- 記録表示：日付範囲で絞り込み、打刻時刻の手動修正・保存
- ICカード忘れ時の手動記録追加
- CSV出力（共有シートで他アプリへ送信）
- 管理者PIN（4桁）による記録表示・利用者管理画面の保護

## 技術構成
- Kotlin + Jetpack Compose（Material3）
- Room（ローカルDB：利用者・打刻記録）
- Android USB Host API（`UsbManager`/`UsbDeviceConnection`のバルク転送）でPaSoRi RC-S380を直接制御。
  初期化・ポーリングのバイトシーケンスは、リポジトリに同梱の `index.html`（WebUSB版）と同じ
  saturday06/webusb-felica 準拠のプロトコルを USB Host API に移植したもの。

## 接続方法
Android端末とPaSoRi RC-S380をUSB OTG変換ケーブル経由で接続してください。
端末にPaSoRiを挿すとUSBデバイス接続のダイアログが表示されるので許可するか、
アプリのトップ画面にある「リーダー接続」ボタンから接続できます。

## ビルド方法
Android Studio（Android SDK 34, JDK 17）で本リポジトリのルートを開き、Gradle同期後に実行してください。
コマンドラインの場合:

```
./gradlew assembleDebug
```

> 本セッションの実行環境はネットワークポリシーにより Google の Maven リポジトリ（dl.google.com）へ
> アクセスできず、Android Gradle Plugin を取得できないためビルド検証は未実施です。
> Android SDK と Google Maven リポジトリにアクセス可能な環境（ローカルPC / Android Studio）でビルドしてください。

## 動作要件
- USBホスト機能（OTG）に対応したAndroid端末（Android 8.0 / API 26 以上）
- PaSoRi RC-S380 と USB OTG変換ケーブル
