package tw.local.riftscan;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 3.6 出裝建議（依敵方陣容）：開記分板認出敵方英雄後，算出對面的傷害類型、坦度、回血與控制，
 * 告訴你防裝與功能裝該怎麼補。還認不出裝備圖示，所以先看英雄；裝備辨識之後再加。
 * 不依賴 Android 類別，方便單元測試。
 */
final class Build {
    /** 定位看起來像物理、實際主要是魔法傷害的英雄。 */
    static final Set<String> AP=Set.of("伊芙琳","卡特蓮娜","卡薩丁","艾克","黛安娜","阿卡莉","費德提克","莉莉亞","茂凱","古拉格斯",
        "加里歐","努努和威朗普","阿姆姆","瑟雷西","辛吉德","科加斯","賽勒斯","雷歐娜","凱能","墨菲特");
    /** 定位看起來像法師、實際主要是物理傷害的英雄。 */
    static final Set<String> AD=Set.of("伊澤瑞爾","剎雅","史矛德","杰西","慨影","鏡爪");
    /** 回血或吸血很重，需要重傷。 */
    static final Set<String> HEAL=Set.of("索拉卡","斯溫","弗拉迪米爾","沃維克","蒙多醫生","歐拉夫","菲歐拉","厄薩斯","悠咪","賽勒斯","娜米","達瑞斯","伊瑞莉雅");

    static String damage(String name,String role){
        if(AP.contains(name))return "ap";
        if(AD.contains(name))return "ad";
        return switch(role==null?"":role){
            case "mage","support"->"ap";
            case "tank"->"tank";
            default->"ad";
        };
    }

    /**
     * @param myRole 我的英雄主要定位（不明給空字串）
     * @param foes   敵方 5 人（"待確認" 或 null 會跳過）
     * @param roles  對應的主要定位
     * @return 2～4 行建議；認出不到 3 人時回傳空字串
     */
    static String advice(String myRole,String[] foes,String[] roles){
        int ap=0,ad=0,tank=0,known=0,assassin=0,cc=0;List<String> heal=new ArrayList<>();
        for(int i=0;i<foes.length;i++){
            String n=foes[i];if(n==null||n.isEmpty()||n.equals("待確認"))continue;
            String r=i<roles.length&&roles[i]!=null?roles[i]:"";
            known++;
            if(r.equals("tank"))tank++;
            switch(damage(n,r)){case "ap"->ap++;case "ad"->ad++;default->{}}
            if(r.equals("assassin"))assassin++;
            if(Focus.ENGAGE.contains(n))cc++;
            if(HEAL.contains(n))heal.add(n);
        }
        if(known<3)return "";
        boolean squishy=myRole.equals("marksman")||myRole.equals("mage")||myRole.equals("support")||myRole.equals("assassin");
        List<String> out=new ArrayList<>();
        out.add("出裝｜對面主傷 AP "+ap+"、AD "+ad+(tank>0?"、坦 "+tank:""));
        if(ap>=ad+2)out.add("第 2～3 件先補魔抗，物防最後再補");
        else if(ad>=ap+2)out.add("第 2～3 件先補護甲，"+(ad>=4?"對面幾乎全物理，可以疊兩件":"魔抗晚點再補"));
        else out.add("傷害混合：先補對你威脅最大那一隻的防禦");
        if(!heal.isEmpty())out.add("重傷：對面有 "+String.join("、",heal.subList(0,Math.min(2,heal.size())))+"，前 3 件內要有重傷");
        if(tank>=2&&!myRole.equals("tank")&&!myRole.equals("support"))out.add("對面 "+tank+" 坦：出穿甲／%生命傷害，不要只堆爆擊");
        if(cc>=2)out.add("控制多（"+cc+" 隻）：鞋子選韌性，"+(squishy?"考慮解控或金身類":"站位別跟後排擠一起"));
        else if(assassin>=2&&squishy)out.add("刺客 "+assassin+" 隻：第 3 件考慮金身／復活類保命裝");
        return String.join("\n",out.subList(0,Math.min(4,out.size())));
    }
}
