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


## 3.2 畫面適配

遊戲擷取和匯入的完整記分板共用座標換算。依畫面高度及記分板可用寬度換算，分別定位左側地圖、中央記分板、右側時鐘。原始比例與整體拉伸的版面會先比對圖示。支援範圍是橫向 4:3 至 3:1，至少 640 × 360。座標測試涵蓋多種比例，不代表已在每種實機上驗證。黑邊、左右留白、摺疊模式或自訂 HUD 仍可能造成偏移。

## 自動測試與打包

推送至 main、推送 v 開頭的標籤、開啟 PR 或手動執行 Actions → Android，即會使用 JDK 21、Gradle 8.10.2 和 SDK 35 執行：

    gradle testDebugUnitTest assembleDebug

測試涵蓋座標、突襲提醒、龍團、兵線與低血量。執行頁的 Artifacts 提供 JUnit 報告、除錯 APK 和 SHA256SUMS。CI 使用臨時除錯簽章，不能直接更新先前已簽署的版本。請用另一台測試裝置或模擬器，避免解除安裝造成資料遺失。流程不會上傳金鑰或自動改動 Releases。

## 發版（固定檔名＋正式簽章）

1. 改 build.gradle 的 versionCode、versionName。
2. 推上 main 後，推一個 v 開頭的標籤（例如 `git tag v3.3 && git push origin v3.3`）。
3. Actions → Release 會用 repo 的 SIGNING_KEYSTORE_B64、SIGNING_STORE_PASSWORD、SIGNING_KEY_ALIAS、SIGNING_KEY_PASSWORD 簽章，跑測試，並把 RiftCoach-<版本>.apk 和固定檔名 RiftCoach.apk 上傳到 Release。沒設 secrets 或簽出來是測試簽章時會直接失敗，不會發出無法覆蓋安裝的版本。

請不要再手動上傳自己簽的 APK，否則簽章會不一致。舊的手動 Release 可以在 Actions → Release → Run workflow 補上 RiftCoach.apk。
