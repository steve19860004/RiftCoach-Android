package tw.local.riftscan;

/** Offline team-composition hints using only roles confirmed by scoreboard OCR. */
final class TeamComposition {
    static final String UNKNOWN="待確認";
    static final class Summary {
        final int alliesKnown,enemiesKnown;
        final String text;
        Summary(int alliesKnown,int enemiesKnown,String text){
            this.alliesKnown=alliesKnown;this.enemiesKnown=enemiesKnown;this.text=text;
        }
    }
    static int count(String[] roles,String role){
        int n=0;
        for(String r:roles)if(role.equals(r))n++;
        return n;
    }
    static int known(String[] roles){
        int n=0;for(String r:roles)if(r!=null&&!r.isEmpty())n++;return n;
    }
    static Summary analyze(String[] allies,String[] enemies){
        if(allies==null||enemies==null||allies.length!=5||enemies.length!=5)
            return new Summary(0,0,"");
        int a=known(allies),e=known(enemies);
        // With fewer than 3 recognized heroes per side, composition advice is not reliable.
        if(a<3||e<3)return new Summary(a,e,"陣容辨識不足（我方 "+a+"/5、敵方 "+e+"/5），先開記分板確認");
        int frontline=count(allies,"tank")+count(allies,"fighter");
        int foeFront=count(enemies,"tank")+count(enemies,"fighter");
        int assassins=count(enemies,"assassin");
        int ranged=count(allies,"marksman")+count(allies,"mage");
        String tip;
        if(frontline==0)tip="我方已辨識英雄缺少前排｜先保留退路，不要單獨先手";
        else if(assassins>=2&&ranged>=2)tip="敵方有多名刺客｜後排保持隊形，優先保留控制技能";
        else if(foeFront>=3)tip="敵方已辨識英雄前排偏多｜先確認輸出位置，避免全隊追進敵方陣型";
        else if(count(allies,"support")==0&&a==5)tip="我方角色資料沒有主定位輔助｜開戰前先確認保護與視野";
        else tip="先確認雙方視野與人數，再決定是否先手";
        String prefix="陣容分析（我方 "+a+"/5、敵方 "+e+"/5）";
        if(a<5||e<5)prefix+="｜部分英雄待確認";
        return new Summary(a,e,prefix+"｜"+tip);
    }
}
