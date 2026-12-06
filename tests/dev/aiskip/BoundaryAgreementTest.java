package dev.aiskip;
public class BoundaryAgreementTest {
 public static void main(String[] args){
  if(!BoundaryAgreement.agrees(31.5,35.5,31.4,35.6))throw new AssertionError("Small timing correction");
  if(!BoundaryAgreement.agrees(20,80,31.5,35.5))throw new AssertionError("Narrow broad candidate");
  if(BoundaryAgreement.agrees(31.5,35.5,20,80))throw new AssertionError("Never expand short ad to half a video");
  if(BoundaryAgreement.agrees(130.5,135.5,127.5,133))throw new AssertionError("Conflicting shifted range rejected");
  if(BoundaryAgreement.agrees(20,80,10,15))throw new AssertionError("Unrelated interval rejected");
  if(BoundaryAgreement.agrees(20,80,Double.NaN,25))throw new AssertionError("Invalid timestamps rejected");
  if(!BoundaryAgreement.agrees(38.5,45.2,38.6,42.8))throw new AssertionError("Independent check may trim excess ordinary content from a short candidate");
  if(!BoundaryAgreement.related(38,45,39,46))throw new AssertionError("Nearby disputed commercial interval may be marked manually");
  if(BoundaryAgreement.related(38,45,38,80))throw new AssertionError("Related interval cannot grow to half a video");
  if(BoundaryAgreement.related(130.5,135.5,127.5,133))throw new AssertionError("Large displacement is still discarded");
  System.out.println("PASS: 10 boundary agreement checks");
 }
}
