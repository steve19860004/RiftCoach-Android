# 激鬥峽谷戰術輔助（RiftCoach Android）

[下載最新版 APK（RiftCoach.apk）](https://github.com/steve19860004/RiftCoach-Android/releases/latest/download/RiftCoach.apk) · [更新內容與 SHA-256](https://github.com/steve19860004/RiftCoach-Android/releases/latest) · [教學頁](https://steve19860004.github.io/timeline-macrodroid-guide/riftcoach.html)

適用台服《激鬥峽谷》，支援 Android 11 以上。上面的下載連結固定不變，永遠指向最新版。v3.1、v3.2 是測試簽章；之後改用正式簽章的第一版需要先移除舊版再安裝一次，之後的版本都能直接覆蓋安裝。
## 使用方式

1. 安裝後在助手試聽附近警報。若要辨識遊戲畫面，需啟用助手無障礙服務，取消「完全不擷取遊戲畫面」，並開啟紅點與語音提醒。
2. 在練習模式開啟完整記分板幾秒，讓助手嘗試辨識重擊與英雄。自動模式可點浮窗指定龍坑方向。
3. 回到助手的個人戰例頁面，查看前後小地圖，標記有利或失利。同英雄、同階段至少三場相似對局後才會顯示比較。

## 限制與隱私

突襲快報可能誤判、延遲或漏報。無法看穿迷霧。過熱或省電會降低取樣頻率。助手未經 Riot 認證，使用前請確認遊戲規範。

無障礙服務可讀取畫面，程式在指定遊戲位於前景時進行本機分析。可關閉紀錄及縮圖，或分別清除戰例與復盤摘要。專案未包含個人歷史、完整對戰截圖或金鑰。

## 建置

使用 JDK 21、Gradle 8.10.2、Android SDK 35，在專案根目錄執行 gradle assembleDebug。最低 Android 11。自行建置使用不同簽章，無法直接覆蓋現有版本。


## 電腦版（PC 1.2）

[下載電腦版（RiftCoachPC.zip）](https://github.com/steve19860004/RiftCoach-Android/releases/latest/download/RiftCoachPC.zip)：Windows 用 USB（ADB）讀手機畫面，即時突襲提醒（同一套「只看我的英雄」規則、Windows 中文語音）與對戰復盤。原始碼在 `pc/`，安裝步驟見 `pc/使用說明.txt`。需要 Python 3、Android Platform Tools，手機開 USB 偵錯。與手機 App 分開執行。

## 3.3 只看我的英雄（聚焦模式，預設開啟）

- 我的英雄：記分板反白那一列，用離線 OCR 讀名字；認錯時可在助手「指定我的英雄」。
- 我的位置：先找小地圖上自己頭像的綠框，找不到時用鏡頭白框中心（拖動視角時會不準）。在基地（泉水）時不提醒。
- 突襲提醒只算跟你有關的四種：敵人連續兩張截圖都往你靠近、你附近的敵人消失（進霧或草，打野加一級）、打野最後動向朝你這路、你附近敵多友少；低血量時再升一級。最高級才播語音（手機內建中文語音，沒有時播「注意附近」），同類 6 秒內不重複。
- 關掉的提醒：全圖新紅點、別處靠攏、河道進入、別路紅點消失、全圖站位建議、隊友復活、經濟差、別路兵線、戰例短提示。龍團分析只在你靠近龍坑時出現，龍倒數縮成一行。
- 戰術改成「我對其他人」：開記分板後顯示對你威脅最高的兩個敵人與應對；對線對手改看開局 1～4 分鐘誰最常和你同路（也可手動指定）；戰例與復盤以你的位置為中心，並記錄每次新增死亡前有沒有跳過突襲提醒。
- 在選項取消「只看我的英雄」就回到 3.2 的全圖提醒。

## 3.2 畫面適配

遊戲擷取和匯入的完整記分板共用座標換算。依畫面高度及記分板可用寬度換算，分別定位左側地圖、中央記分板、右側時鐘。原始比例與整體拉伸的版面會先比對圖示。支援範圍是橫向 4:3 至 3:1，至少 640 × 360。座標測試涵蓋多種比例，不代表已在每種實機上驗證。黑邊、左右留白、摺疊模式或自訂 HUD 仍可能造成偏移。

## 自動測試與打包

推送至 main、推送 v 開頭的標籤、開啟 PR 或手動執行 Actions → Android，即會使用 JDK 21、Gradle 8.10.2 和 SDK 35 執行：

    gradle testDebugUnitTest assembleDebug

測試涵蓋座標、突襲提醒、聚焦模式（自己位置、逼近、消失、打野動向、人數、威脅排序）、龍團、兵線與低血量。執行頁的 Artifacts 提供 JUnit 報告、除錯 APK 和 SHA256SUMS。CI 使用臨時除錯簽章，不能直接更新先前已簽署的版本。請用另一台測試裝置或模擬器，避免解除安裝造成資料遺失。流程不會上傳金鑰或自動改動 Releases。

## 發版（固定檔名＋正式簽章）

1. 改 build.gradle 的 versionCode、versionName。
2. 推上 main 後，推一個 v 開頭的標籤（例如 `git tag v3.3 && git push origin v3.3`）。
3. Actions → Release 會用 repo 的 SIGNING_KEYSTORE_B64、SIGNING_STORE_PASSWORD、SIGNING_KEY_ALIAS、SIGNING_KEY_PASSWORD 簽章，跑測試，並把 RiftCoach-<版本>.apk 和固定檔名 RiftCoach.apk 上傳到 Release。沒設 secrets 或簽出來是測試簽章時會直接失敗，不會發出無法覆蓋安裝的版本。

請不要再手動上傳自己簽的 APK，否則簽章會不一致。舊的手動 Release 可以在 Actions → Release → Run workflow 補上 RiftCoach.apk。
