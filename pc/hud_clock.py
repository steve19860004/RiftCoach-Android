"""Read the fixed HUD clock for the calibrated iQOO layout."""
import cv2
import numpy as np


def clock_glyphs(crop):
    light=np.min(crop.astype(np.float32),axis=2)
    strokes=light-cv2.GaussianBlur(light,(0,0),2.4)
    vectors=[]
    for x in (11,22,40,51):
        patch=strokes[10:25,x:x+12].copy()
        patch-=patch.mean()
        vectors.append((patch/max(np.linalg.norm(patch),1.)).ravel())
    return np.array(vectors)


class HudClock:
    def __init__(self, file):
        with np.load(file,allow_pickle=False) as data:
            self.labels=data['labels']
            self.samples=data['samples']

    def read(self, frame):
        h,w=frame.shape[:2]
        if abs(w/h-2.2)>.025:return None
        crop=frame[round(h*39/1080):round(h*71/1080),round(w*1780/2376):round(w*1855/2376)]
        if crop.size==0:return None
        glyphs=clock_glyphs(cv2.resize(crop,(75,32)))
        scores=glyphs @ self.samples.T
        digits=[]
        for row in scores:
            by_digit=np.array([row[self.labels==i].max() if np.any(self.labels==i) else -1 for i in range(10)])
            first,second=np.argsort(by_digit)[-2:][::-1]
            if by_digit[first]<.70 or by_digit[first]-by_digit[second]<.025:return None
            digits.append(int(first))
        a,b,c,d=digits
        return (10*a+b)*60+10*c+d if c<6 else None
