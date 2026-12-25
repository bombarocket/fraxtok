import java.math.BigInteger;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.security.*;import java.security.interfaces.*;import java.security.spec.*;
/** keygen <private>          creates the update key and prints the public one (hex)
 *  sign <private> <dex> <abi> <build>   prints sha256 and signature */
public final class SignPatch {
 static String hex(byte[] b){return String.format("%0"+b.length*2+"x",new BigInteger(1,b));}
 public static void main(String[] a)throws Exception{
  Path k=Path.of(a[1]);
  if(a[0].equals("keygen")){if(Files.exists(k))throw new IllegalStateException("key exists");KeyPairGenerator g=KeyPairGenerator.getInstance("EC");g.initialize(new ECGenParameterSpec("secp256r1"));KeyPair p=g.generateKeyPair();Files.write(k,p.getPrivate().getEncoded());System.out.println(hex(p.getPublic().getEncoded()));return;}
  PrivateKey key=KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(k)));
  String sha=hex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(a[2]))));
  Signature s=Signature.getInstance("SHA256withECDSA");s.initSign(key);s.update(("fraxtok-patch|"+Integer.parseInt(a[3])+"|"+Integer.parseInt(a[4])+"|"+sha).getBytes(StandardCharsets.US_ASCII));
  System.out.println(sha);System.out.println(hex(s.sign()));
 }
}
