# 傾き迷路アラーム (TiltAlarm)

アラームが鳴ったら、スマホを傾けて「傾き迷路」をゴールさせるまで止められない Android 向け目覚ましアプリです。

## 機能
- `AlarmManager.setAlarmClock()` による正確なアラーム（Doze中でも発火・追加の正確アラーム権限不要）
- ForegroundService で `USAGE_ALARM` のアラーム音をループ再生
- ロック画面の上に迷路画面を表示（Full-Screen Intent）
- 迷路は毎回ランダム生成（深さ優先探索）。傾きの基準は画面を開いた瞬間の姿勢（キャリブレーション）
- 難易度 3 段階（うとうと / すっきり / 絶対起きる）… `Difficulty.kt` で調整
- スワイプ終了されても 1 秒後にサービスを再起動／音量を最大に固定／戻るボタン無効
- 緊急解除（右下を 10 秒長押し）、端末再起動後の再登録、毎日繰り返し

## ビルド
1. Android Studio (Koala 以降) で **Open** → このフォルダを選択（Gradle Wrapper は自動生成されます）
2. 実機（Android 8.0 以上）で実行。※センサーを使うためエミュレータより実機推奨
3. CLI の場合: `gradle wrapper --gradle-version 8.7` の後 `./gradlew assembleDebug`

GitHub Actions（`.github/workflows/build.yml`）で push 時に debug APK を自動ビルドします。

## 構成
| ファイル | 役割 |
|---|---|
| `MainActivity` | 時刻・難易度の設定、テスト鳴動、権限リクエスト |
| `AlarmScheduler` / `AlarmReceiver` / `BootReceiver` | アラーム予約・発火・再起動後の復元 |
| `AlarmService` | 音のループ再生、通知、再起動処理、音量固定 |
| `AlarmActivity` | ロック画面上のミッション画面（戻る無効・緊急解除） |
| `MazeView` | 迷路生成・物理演算・当たり判定・描画 |
| `TiltSensorManager` | 重力センサーによる傾き取得（ゼロ点補正付き） |
| `Difficulty` | 難易度パラメータ |

## 今後の拡張アイデア
- 緊急解除を「ランダム8桁入力」付きにする / 複数アラーム / 曜日指定 / アラーム音の選択
- 起床までの所要時間ログ、固定コースのステージ追加
