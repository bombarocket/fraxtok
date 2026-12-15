package dev.aiskip;

/** Require commercial context independently of timestamp confidence. */
final class AdEvidence {
 static boolean accepted(String context,String cue,String quote,double confidence){
  return evidence(context,cue,quote)&&confidence>=.9&&confidence<=1;
 }
 static boolean candidate(String context,String cue,String quote,double confidence){return evidence(context,cue,quote)&&confidence>=.65&&confidence<=1;}
 static boolean marked(String context,String cue,String quote,double confidence){return evidence(context,cue,quote)&&confidence>=.75&&confidence<=1;}
 static boolean contextValid(String context,String cue){
  return ("embedded_sponsor".equals(context)||"standalone_ad".equals(context))&&("purchase_offer".equals(cue)||"promo_code".equals(cue)||"install_or_visit_offer".equals(cue)||"paid_partnership".equals(cue));
 }
 private static boolean evidence(String context,String cue,String quote){
  return contextValid(context,cue)&&(OfferProof.explicit(quote)||LocalEvidence.overlayOffer(quote));
 }
 static boolean automatic(String context,long start,long end,long duration){
  return ("embedded_sponsor".equals(context)||"standalone_ad".equals(context))&&duration>0&&end-start<duration*.65;
 }
}
