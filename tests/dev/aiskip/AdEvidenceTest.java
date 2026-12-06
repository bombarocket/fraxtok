package dev.aiskip;
public final class AdEvidenceTest {
 static int checks;static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  check(!AdEvidence.accepted("edit","install_or_visit_offer","Download the app now",.99),"an edit cannot become an ad from confidence alone");
  check(!AdEvidence.accepted("non_commercial","purchase_offer","I bought a phone yesterday",.99),"story dialogue is not a sponsor pitch");
  check(!AdEvidence.accepted("embedded_sponsor","brand_mention","MUMU VPN",.99),"a brand name alone is insufficient");
  check(!AdEvidence.accepted("embedded_sponsor","none","cool cinematic transitions",.99),"visual transitions are not commercial evidence");
  check(!AdEvidence.accepted("embedded_sponsor","promo_code","",.99),"a claimed promo code requires a quote");
  check(!AdEvidence.accepted("embedded_sponsor","promo_code","Use code STORY for a discount",.89),"uncertain advertising is rejected");
  check(AdEvidence.accepted("embedded_sponsor","promo_code","Use code STORY for a discount",.98),"explicit sponsor offer is accepted");
  check(AdEvidence.accepted("embedded_sponsor","install_or_visit_offer","Install this VPN using the link in my profile",.98),"VPN call to action is accepted");
  check(AdEvidence.accepted("embedded_sponsor","install_or_visit_offer","Download Rub App from the link below",.98),"app promotion is accepted without a VPN brand");
  check(AdEvidence.accepted("embedded_sponsor","purchase_offer","Buy these headphones with a 20 percent discount",.98),"shop product offer is accepted");
  check(AdEvidence.accepted("embedded_sponsor","promo_code","Enter GAME2026 for a welcome bonus in this game",.98),"game promotion is accepted");
  check(!AdEvidence.automatic("standalone_ad",0,30000,30000),"whole-video classification cannot silently skip an edit");
  check(AdEvidence.automatic("standalone_ad",30566,35566,296704),"short standalone ad insertion inside longer video auto-skips");
  check(!AdEvidence.automatic("embedded_sponsor",0,25000,30000),"near-whole-video result requires a manual decision");
  check(AdEvidence.automatic("embedded_sponsor",31000,36000,266000),"a short sponsor break can auto skip");
  check(AdEvidence.candidate("embedded_sponsor","install_or_visit_offer","Download Rub App from the link below",.68),"possible non-VPN offer reaches verification");
  check(!AdEvidence.marked("embedded_sponsor","promo_code","Use code STORY for a discount",.68),"weak candidate is not prematurely displayed");
  check(AdEvidence.marked("embedded_sponsor","purchase_offer","Buy these headphones with a discount",.82),"plausible commercial offer may receive a manual mark");
  check(!AdEvidence.accepted("embedded_sponsor","purchase_offer","Buy these headphones with a discount",.82),"manual mark does not lower automatic confidence requirement");
  check(!AdEvidence.candidate("edit","promo_code","GAME2026 cinematic montage",.99),"expanded search still rejects edit context");
  check(!AdEvidence.candidate("embedded_sponsor","none","VPN brand on a watermark",.99),"expanded search still requires a commercial offer");
  check(AdEvidence.candidate("embedded_sponsor","promo_code","UnknownDrop: deposit bonus using code STORY",.82),"unfamiliar drop service deposit promotion reaches verification");
  check(AdEvidence.candidate("embedded_sponsor","install_or_visit_offer","Upgrade your skins on this site using the link below",.88),"skin upgrader promotion needs no advertiser allowlist");
  check(AdEvidence.marked("embedded_sponsor","purchase_offer","Open a case on this website for a starter reward",.81),"unknown case service offer can be marked manually");
  check(!AdEvidence.candidate("non_commercial","purchase_offer","This old screenshot shows a deposit bonus",.99),"non-commercial discussion of gambling remains excluded");
  System.out.println("PASS: "+checks+" commercial evidence checks");
 }
}
