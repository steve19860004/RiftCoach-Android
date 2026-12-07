package tw.local.riftscan;

/**
 * 關鍵時機：龍／巴龍快重生時，依你和龍坑的距離算出「幾秒後該出發」；自己的閃現冷卻。
 * 只看畫面與提醒，不做任何自動操作。不依賴 Android 類別，方便單元測試。
 */
final class Timing {
    /** 龍坑中心（與 DragonPlan.near 相同）：1 = 上半河道，2 = 下半河道。 */
    static final MapAlerts.Mark PIT_UP=new MapAlerts.Mark(88,90,0),PIT_DOWN=new MapAlerts.Mark(190,192,0);
    /** 提早 10 秒到龍坑卡位。 */
    static final int EARLY=10,AT_PIT=35;

    int flashCd=150;
    long flashAt=-1;
    boolean flashSaid=true;
    /** 已經講過「現在出發」的物件重生時間（遊戲秒），避免重複。 */
    int saidDue[]={-1,-1},warnedDue[]={-1,-1};

    void newMatch(){flashAt=-1;flashSaid=true;saidDue[0]=saidDue[1]=warnedDue[0]=warnedDue[1]=-1;}

    /** 使用者按「閃」：記下閃現使用時間；開始後 3 秒內再按一次就取消（按錯）。 */
    boolean toggleFlash(long now){
        if(flashAt>=0&&now-flashAt<3000){flashAt=-1;flashSaid=true;return false;}
        flashAt=now;flashSaid=false;return true;
    }
    /** 閃現還要幾秒（0 = 好了，-1 = 沒在計時）。 */
    int flashLeft(long now){
        if(flashAt<0)return -1;
        long left=flashCd*1000L-(now-flashAt);
        return left<=0?0:(int)((left+999)/1000);
    }
    /** 閃現剛好轉好時回傳 true（只回傳一次）。 */
    boolean flashReady(long now){
        if(flashAt<0||flashSaid||flashLeft(now)!=0)return false;
        flashSaid=true;return true;
    }

    static MapAlerts.Mark pit(int side){return side==1?PIT_UP:side==2?PIT_DOWN:null;}

    /**
     * @param me         我的位置（不明為 null）
     * @param game       遊戲秒數
     * @param dragon     元素龍還剩幾秒（不明 -1）
     * @param baron      巴龍還剩幾秒（不明 -1）
     * @param dragonSide 龍坑在哪邊：0 不明、1 上、2 下（巴龍在另一邊）
     */
    Focus.Threat objective(MapAlerts.Mark me,int game,int dragon,int baron,int dragonSide){
        Focus.Threat best=null;
        for(int i=0;i<2;i++){
            int left=i==0?dragon:baron;if(left<=0||left>90)continue;
            String name=i==0?"龍":"巴龍";
            int side=dragonSide==0?0:i==0?dragonSide:3-dragonSide;
            int due=game+left;
            MapAlerts.Mark p=pit(side);
            Focus.Threat t;
            if(p==null||me==null){
                if(left>60)continue;
                boolean say=left<=45&&warnedDue[i]!=due;
                t=new Focus.Threat(1,Focus.TIMING,name+" "+left+" 秒後出現｜先推線，準備往河道",name+"快出現了，準備過去");
                if(say){warnedDue[i]=due;t.speak=true;}
            }else{
                double d=Focus.dist(me,p);
                if(d<=AT_PIT)continue;   // 已經在龍坑附近，交給龍團分析
                int walk=(int)Math.round((d-20)/Focus.WALK),leave=left-walk-EARLY;
                String where=side==1?"上河道":"下河道";
                if(leave>0){
                    if(leave>40)continue;
                    t=new Focus.Threat(1,Focus.TIMING,name+" "+left+" 秒｜走過去約 "+walk+" 秒，"+leave+" 秒後往"+where+"出發",name+leave+"秒後出發");
                }else{
                    t=new Focus.Threat(2,Focus.TIMING,name+" "+left+" 秒｜現在往"+where+"移動（約 "+walk+" 秒）","現在往"+where+"，準備打"+name);
                    if(saidDue[i]!=due){saidDue[i]=due;t.speak=true;}
                }
            }
            if(best==null||t.level>best.level||t.speak&&!best.speak)best=t;
        }
        return best;
    }
}
