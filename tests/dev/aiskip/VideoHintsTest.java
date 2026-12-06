package dev.aiskip;
public class VideoHintsTest {
 public static void main(String[] args){
  if(!VideoHints.vpnTag("История #MUMUVPN #дорама"))throw new AssertionError("VPN tag");
  if(!VideoHints.vpnTag("#лучший_впн"))throw new AssertionError("Russian tag");
  if(VideoHints.vpnTag("Герой сказал VPN #эдит"))throw new AssertionError("Mention is not a hashtag");
  if(VideoHints.vpnTag("#дорама #edit #история")||VideoHints.vpnTag(null))throw new AssertionError("Unrelated tags");
  if(!VideoHints.commercialTag("#rubapp #история"))throw new AssertionError("App sponsor hint");
  if(!VideoHints.commercialTag("#реклама #дорама"))throw new AssertionError("Generic sponsor hint");
  if(!VideoHints.commercialTag("#промокод_магазина"))throw new AssertionError("Shop promo hint");
  if(VideoHints.commercialTag("#эдит #дорама"))throw new AssertionError("Ordinary edit not a commercial hint");
  if(!VideoHints.commercialTag("#Rub_App #история"))throw new AssertionError("Underscored app hint");
  if(!VideoHints.commercialTag("#партнёрский #скидка"))throw new AssertionError("Partner and discount hints");
  if(!VideoHints.commercialTag("#affiliate #referral"))throw new AssertionError("Affiliate hints");
  if(!VideoHints.commercialTag("#unknown_drop"))throw new AssertionError("Unknown drop hint");
  if(!VideoHints.commercialTag("#skin_upgrader"))throw new AssertionError("Skin upgrade hint");
  if(!VideoHints.commercialTag("#апгрейдер #кейсы"))throw new AssertionError("Russian upgrade hint");
  if(!VideoHints.commercialTag("#бонус_депозит"))throw new AssertionError("Deposit reward hint");
  if(VideoHints.commercialTag("#CS2 #gameplay #история"))throw new AssertionError("Game name alone is not a sponsor hint");
  java.util.List<String> anch=VideoHints.anchors("Мой новый ролик! Промокод: ZEBRA20 @my_sponsor_bot t.me/fast_vpn erid: 2Vtzq");
  if(!anch.contains("zebra20")||!anch.contains("mysponsorbot")||!anch.contains("fastvpn"))throw new AssertionError("metadata anchors extraction");
  for(String tag:new String[]{"#казино","#ставки","#airdrop","#заработок","#донат","#артикул"})if(!VideoHints.commercialTag(tag+" #история"))throw new AssertionError("Junk ad hint "+tag);
  if(VideoHints.commercialTag("#история #дорама #эдит"))throw new AssertionError("story tags stay neutral");
  System.out.println("PASS: 25 hashtag and anchor hint checks");
 }
}
