# NutNut

NutNut 是一支開放原始碼的 Android 程式代理。它把 OpenCode 那類「跟模型對話，並讓模型讀寫工作區檔案」的流程放在手機上：選一個 OpenAI 相容端點、選一個資料夾，然後用繁體中文下指示。模型建立或改過的檔案會留在你選的資料夾裡。

目前版本：**0.1.0**。授權：MIT。

## 為什麼用 Kotlin 與 Jetpack Compose

原生 Android，一種語言，沒有額外的執行環境。金鑰要用 Android Keystore（`EncryptedSharedPreferences`），工作區要用儲存空間存取架構（SAF），背景工作要用前景服務。這些都是平台 API，用 Kotlin 直接呼叫最清楚，APK 也不必帶一套 UI 引擎。

介面使用 Jetpack Compose，但視覺是 Windows 95/98：銀灰窗面、深藍標題列、立體凹凸框、直角按鈕。配色對齊 [98.css](https://github.com/jdan/98.css) 與 [windows-lib](https://github.com/veronicadip/windows-lib) 那類經典樣式，不是把 Material 預設主題換個顏色。

實作時對過 [Android skills](https://github.com/android/skills) 裡跟這個 app 有關的部分：

- 單一 Activity，畫面狀態上提，清單用 `LazyColumn` 並帶 `key`。
- 工作區只用 SAF 的樹狀 URI 與可持久授權，不申請「讀取所有檔案」。
- 前景服務宣告 `dataSync`，通知點擊用 `FLAG_IMMUTABLE` 的 explicit `PendingIntent`。
- `targetSdk` 35，內容避開系統列與鍵盤（edge-to-edge + insets）。
- API 金鑰放在 `EncryptedSharedPreferences`，`allowBackup` 關閉，避免備份把密文拷走。

## 功能（v0.1.0）

- 第一次開啟的設定流程：預設供應商或自訂端點、基礎網址、API 金鑰、模型、工作區資料夾。可先送一個很短的請求測試連線。
- 預設：OpenAI、OpenRouter、Groq、DeepSeek、Gemini 的 OpenAI 相容端點、Ollama、自訂。模型名稱是範例，請依供應商文件修改。
- 工作階段、串流回覆、本地紀錄（Room）。
- 工具：`list_dir`、`read_file`、`write_file`、`edit_file`、`search_files`。路徑不能跳出工作區。
- 前景服務與通知。按 Home 離開後，這一回合會繼續；通知可回到該工作階段。
- 啟動時查詢 `clipy-dev/nutnut` 的 GitHub Releases。若有較新版本，以視窗詢問是否下載 APK。
- 介面語系固定為繁體中文（台灣）。字型是 [俐方體11號](https://github.com/ACh-K/Cubic-11)（SIL OFL 1.1），授權全文在 `third_party/cubic11/OFL.txt`，也放進 APK 的 assets。

## 建置

需要 JDK 17 以上與 Android SDK 35（platforms、build-tools 35.0.0）。

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

偵錯 APK 在 `app/build/outputs/apk/debug/`。版本欄位在 `app/build.gradle.kts` 的 `nutnutVersion`（`versionName`）與 `nutnutVersionCode`（`versionCode`）。合併到 `main` 之後，Actions 會自己提高這兩個欄位、打 tag、建置 APK 並發布。不需要手動下 tag。Android 只有在 `versionCode` 變大時才會蓋過已安裝的版本。

## 自動合併、發版與簽章

`.github/workflows/release.yml`：

- Pull request：跑單元測試與 debug APK。通過後對同一個 repo 的 PR 執行 `gh pr merge --auto --squash`。若自動合併還沒打開，會再試一次立即 squash merge。
- 推上 `main`：依 conventional commits 決定版號（`feat!` 或 `BREAKING CHANGE` 升主版、`feat` 升次版、其他升修訂版），`versionCode` 加 1，提交 `chore: release x.y.z [nutnut-release]`，打 `vX.Y.Z`，建置 APK，建立 GitHub Release。
- 這個發版提交由 `github-actions[bot]` 推上，而且訊息含 `[nutnut-release]`。用預設的 `GITHUB_TOKEN` 推送不會再觸發 workflow，所以不會一直發版。
- 用 `GITHUB_TOKEN` 合併 PR 也不會產生會啟動 Actions 的 push。合併成功後，workflow 會再 `workflow_dispatch` 一次，帶 `release=true`，在 `main` 上發版。
- 手動推上 `v*` tag 仍會建置並發布，當作備援。

倉庫必須打開這些設定，否則合併或推版會被 GitHub 拒絕：

1. **Settings → General → Pull Requests → Allow auto-merge**。目前是關閉的。`gh pr merge --auto` 需要它。Squash merge 保持允許。
2. **Settings → Actions → General → Workflow permissions → Read and write permissions**。Workflow 檔裡的 `contents: write` 與 `pull-requests: write` 不能超過這個上限。發版提交、tag、Release，以及合併 PR 都要用寫入權限。
3. 若 `main` 有分支保護或 ruleset，而且要求先開 PR 才能推，請讓 **github-actions[bot]** 可以略過（bypass）。發版是直接推上 `main`，不是再開一個 PR。

正式簽章使用這四個 repository secrets。都是選用的：

| Secret | 內容 |
| --- | --- |
| `NUTNUT_KEYSTORE_BASE64` | keystore 檔的 base64，不要換行 |
| `NUTNUT_KEYSTORE_PASSWORD` | keystore 密碼 |
| `NUTNUT_KEY_ALIAS` | 金鑰別名 |
| `NUTNUT_KEY_PASSWORD` | 金鑰密碼 |

產生 keystore 與 secret 的方式：

```bash
keytool -genkeypair -v \
  -keystore nutnut-release.jks \
  -storetype JKS \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias nutnut
base64 -w 0 nutnut-release.jks
```

不要把 `.jks` 提交進版本庫。四個 secret 都有值時，workflow 執行 `assembleRelease`，APK 以這個 keystore 簽名。任一個缺少時，改上傳 AGP 自動簽名的 debug APK，讓 workflow 仍然產出可安裝的檔案。debug 簽章每次在新的 runner 上可能不同，不能當成後續更新的固定簽章；要讓使用者能覆蓋安裝，請設定正式 secrets。

應用內更新會優先下載檔名不含 `debug` 的 `.apk`。

## 架構

- `logic`：路徑檢查、版本比較、SSE 解析、單次取代。這些不依賴 Android，由單元測試覆蓋。
- `data`：Room 工作階段、加密的供應商清單、工作區 URI。
- `agent`：Chat Completions 串流、工具迴圈（最多 8 回合）。
- `service`：`AgentForegroundService` 在回合進行時維持前景服務。
- `ui`：Win98 元件與設定、對話、工作區畫面。

供應商的基礎網址必須已經包含路徑，例如 `https://api.openai.com/v1`。程式會請求 `{基礎網址}/chat/completions`。金鑰留空時不送 `Authorization`，給本機或區域網路的 Ollama 用。`127.0.0.1` 指的是手機自己，不是你的電腦。

## 限制

- 沒有終端機。Android 沒有一個可以在使用者選的資料夾裡跑任意命令的環境，所以 v0.1.0 只有檔案工具。
- 同一時間只有一個工作階段在執行。
- 從最近使用的程式列表劃掉，或系統殺掉行程，進行中的回合會停。下次開啟時，未完成的串流會標成中斷。前景服務降低被殺掉的機會，但不保證 OEM 讓它活著，也沒有額外的喚醒鎖。
- 工具回合上限 8。讀取、寫入、搜尋都有大小與數量上限。
- 為了區域網路的 HTTP 端點，允許明文流量。
- 俐方體11號沒有收進的罕用字會缺字。介面字級是 12sp，讓點陣在整數倍時比較清楚。
- 更新下載使用系統的 `DownloadManager`。安裝仍要你在通知裡確認。尚未發布過 Release 時，檢查更新會得到「尚無已發布的版本」。
- 端點必須實作 OpenAI Chat Completions，並支援 `tools` 與 SSE（`stream: true`）。若對方忽略串流、直接回 JSON，也會解析。

## English

NutNut is a native Android coding agent. You point it at an OpenAI-compatible endpoint and a folder on the phone; it streams a reply and can list, read, write, edit, and search files in that folder. The UI is Traditional Chinese, Windows 98 style, written in Kotlin and Jetpack Compose. API keys stay in `EncryptedSharedPreferences`. A foreground service keeps a turn running after you leave the app. GitHub Actions tests pull requests and queues a squash auto-merge. Each push to `main` bumps `versionName` and `versionCode`, tags `vX.Y.Z`, and publishes the APK. A pull request merged by `GITHUB_TOKEN` does not emit that push, so the merge job dispatches the same workflow with `release=true`. The release commit is marked `[nutnut-release]` and is pushed with `GITHUB_TOKEN`, which does not start another workflow run. If the release-keystore secrets are absent, the workflow uploads a debug-signed APK instead. Turn on Allow auto-merge, Actions read and write permissions, and a bypass for `github-actions[bot]` if `main` requires pull requests.

## 授權

程式碼為 MIT License，見 `LICENSE`。

俐方體11號（Cubic 11）為 SIL Open Font License 1.1，見 `third_party/cubic11/OFL.txt`。保留名稱為 Cubic、俐方體。
