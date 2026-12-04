package dev.aiskip;
final class BoundaryAgreement {
 static boolean sameBanner(double start,double end,double refinedStart,double refinedEnd){return Double.isFinite(start)&&Double.isFinite(end)&&Double.isFinite(refinedStart)&&Double.isFinite(refinedEnd)&&end>start&&refinedEnd>refinedStart&&Math.abs(start-refinedStart)<=5.5&&Math.abs(end-refinedEnd)<=5.5&&Math.min(end,refinedEnd)-Math.max(start,refinedStart)>.2&&refinedEnd-refinedStart<=Math.max(12,(end-start)*4);}
 static boolean visual(double start,double end,double refinedStart,double refinedEnd){if(!Double.isFinite(start)||!Double.isFinite(end)||!Double.isFinite(refinedStart)||!Double.isFinite(refinedEnd)||end<=start||refinedEnd<=refinedStart)return false;double overlap=Math.max(0,Math.min(end,refinedEnd)-Math.max(start,refinedStart));return Math.abs(start-refinedStart)<=4.5&&Math.abs(end-refinedEnd)<=4.5&&overlap/Math.max(end-start,refinedEnd-refinedStart)>=.35;}
 static boolean related(double start,double end,double refinedStart,double refinedEnd){
  if(!Double.isFinite(start)||!Double.isFinite(end)||!Double.isFinite(refinedStart)||!Double.isFinite(refinedEnd)||end<=start||refinedEnd<=refinedStart)return false;
  double overlap=Math.max(0,Math.min(end,refinedEnd)-Math.max(start,refinedStart));
  return Math.abs(start-refinedStart)<=1.75&&Math.abs(end-refinedEnd)<=1.75&&overlap/Math.max(end-start,refinedEnd-refinedStart)>=.6;
 }
 static boolean agrees(double start,double end,double refinedStart,double refinedEnd){
  if(!Double.isFinite(start)||!Double.isFinite(end)||!Double.isFinite(refinedStart)||!Double.isFinite(refinedEnd)||end<=start||refinedEnd<=refinedStart)return false;
  if(Math.abs(start-refinedStart)<=.8&&Math.abs(end-refinedEnd)<=.8)return true;
  // A second pass may narrow an overly broad candidate, but may not grow it.
  return refinedStart>=start-.3&&refinedEnd<=end+.3&&refinedEnd-refinedStart<end-start-.5;
 }
}
