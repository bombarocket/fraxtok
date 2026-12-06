package dev.aiskip;
import java.net.*;import java.io.*;
public class FailureMessagesTest {
 public static void main(String[] args){
  try{
   I18n.testOverride=Boolean.TRUE;
   if(!FailureMessages.network(new UnknownHostException("secret-url")).contains("DNS"))throw new AssertionError("DNS ru");
   if(!FailureMessages.network(new SocketTimeoutException()).contains("Тайм-аут"))throw new AssertionError("Timeout ru");
   if(!FailureMessages.api(429).contains("Лимит"))throw new AssertionError("Quota ru");
   if(!FailureMessages.api(503).contains("Google"))throw new AssertionError("Server ru");
   if(FailureMessages.network(new IOException("private signed URL or key")).contains("private"))throw new AssertionError("Secrets must not reach UI ru");
   if(!FailureMessages.network(new IOException("File processing status HTTP 503")).contains("503"))throw new AssertionError("Upload API status ru");

   I18n.testOverride=Boolean.FALSE;
   if(!FailureMessages.network(new UnknownHostException("secret-url")).contains("DNS"))throw new AssertionError("DNS en");
   if(!FailureMessages.network(new SocketTimeoutException()).contains("Timeout"))throw new AssertionError("Timeout en");
   if(!FailureMessages.api(429).contains("quota"))throw new AssertionError("Quota en");
   if(!FailureMessages.api(503).contains("Google"))throw new AssertionError("Server en");
   if(FailureMessages.network(new IOException("private signed URL or key")).contains("private"))throw new AssertionError("Secrets must not reach UI en");
   if(!FailureMessages.network(new IOException("File processing status HTTP 503")).contains("503"))throw new AssertionError("Upload API status en");
   System.out.println("PASS: 12 visible error classification checks (RU + EN)");
  }finally{I18n.testOverride=null;}
 }
}
