import sys,json;sys.path.insert(0,sys.argv[1])
from pathlib import Path
from build_advice import advice,voice,AP,AD,HEAL,ENGAGE
roles=json.loads((Path(sys.argv[1])/'coach_roles.json').read_text(encoding='utf8'))
missing=[n for n in AP|AD|HEAL|ENGAGE if n not in roles]
assert not missing,missing
assert advice('marksman',['阿璃','劫',''],roles)==[]
a=advice('marksman',['阿璃','卡特蓮娜','黛安娜','索拉卡','凱特琳'],roles)
assert '先補魔抗' in a[1] and any('重傷' in l and '索拉卡' in l for l in a),a
b=advice('fighter',['凱特琳','劫','蓋倫','燼','歐拉夫'],roles)
assert '先補護甲' in b[1],b
c=advice('marksman',['墨菲特','布里茨','趙信','凱特琳','拉克絲'],roles)
assert any('韌性' in l for l in c) and len(c)<=4,c
assert voice(a) and '｜' not in voice(a)
print('ok')
