"""PC 1.5 語音分級：緊急先響警告音再唸、次要不打斷緊急、建議等安全空檔才唸。

等級 3（很近、多人過來、可能在你身邊草叢）：先響兩聲「嗶嗶」再唸，會打斷任何正在唸的句子。
等級 2：直接唸，但不打斷正在唸的等級 3。
建議（出裝等）：排隊等空檔。空檔＝15 秒內沒有等級 2 以上的威脅、也 15 秒沒唸任何東西，或畫面變灰（陣亡）。
"""
import math
import struct
import time
import wave

import cv2 as cv

CALM_S = 15
GRAY_S = 28   # 畫面中央平均飽和度低於這個值＝陣亡灰畫面（待實機校正）


def make_tone(path):
    """產生「嗶、嗶」兩聲警告音 WAV。"""
    rate = 22050
    data = bytearray()
    for freq, dur in ((1320, .12), (0, .06), (1320, .12)):
        n = int(rate * dur)
        for i in range(n):
            fade = min(1, i / 200, (n - i) / 200)
            v = int(9000 * fade * math.sin(2 * math.pi * freq * i / rate)) if freq else 0
            data += struct.pack('<h', v)
    with wave.open(str(path), 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(bytes(data))


def gray(im):
    """陣亡時整個畫面變灰；只看中央，避開彩色的按鈕和小地圖。"""
    h, w = im.shape[:2]
    mid = cv.resize(im[int(h * .15):int(h * .85), int(w * .2):int(w * .8)], (176, 80), interpolation=cv.INTER_AREA)
    return float(cv.cvtColor(mid, cv.COLOR_BGR2HSV)[:, :, 1].mean()) < GRAY_S


class Announcer:
    """say(text, tone) 要回傳有 poll()/terminate() 的程序物件。"""

    def __init__(self, say, now=time.monotonic):
        self.say, self.now = say, now
        self.proc, self.level, self.tips = None, 0, []
        self.last_threat = -1e9
        self.last_spoke = now()   # 剛開始（讀取畫面）先等 15 秒再唸建議

    def busy(self):
        return self.proc is not None and self.proc.poll() is None

    def stop(self):
        if self.busy():
            self.proc.terminate()

    def _speak(self, text, level, tone=False):
        self.stop()
        self.proc, self.level, self.last_spoke = self.say(text, tone), level, self.now()

    def seen(self, level):
        """每張即時畫面回報目前威脅等級，用來判斷安不安全。"""
        if level >= 2:
            self.last_threat = self.now()

    def threat(self, th):
        """focus 判斷要唸的威脅。回傳是否真的唸了。"""
        self.seen(th.level)
        if th.level < 3 and self.busy() and self.level >= 3:
            return False
        self._speak(th.voice, th.level, th.level >= 3)
        return True

    def tip(self, text):
        if text and text not in self.tips:
            self.tips.append(text)

    def manual(self, text):
        """使用者按按鈕要唸的，馬上唸。"""
        self._speak(text, 1)

    def tick(self, dead=False):
        """有空檔就唸下一則建議；回傳是否唸了。"""
        if not self.tips or self.busy():
            return False
        t = self.now()
        if dead or (t - self.last_threat >= CALM_S and t - self.last_spoke >= CALM_S):
            self._speak(self.tips.pop(0), 1)
            return True
        return False
