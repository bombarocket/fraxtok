package dev.aiskip;
import java.net.*;import java.io.*;import javax.net.ssl.SSLException;
final class FailureMessages {
 static String api(int code){switch(code){case 400:return I18n.t("Google не принял видео или запрос (API 400)","Google rejected video or request (API 400)");case 401:return I18n.t("Ключ API отклонён (401)","API key rejected (401)");case 403:return I18n.t("Google запретил доступ: проверь ключ и разрешения (403)","Google denied access: check key and permissions (403)");case 404:return I18n.t("Выбранная модель или файл недоступны (404)","Selected model or file unavailable (404)");case 429:return I18n.t("Лимит Gemini исчерпан (429)","Gemini quota limit reached (429)");case 500:case 502:case 503:case 504:return I18n.t("Сбой или перегрузка Google (API "+code+")","Google server error or overload (API "+code+")");default:return I18n.t("Ошибка Gemini API "+code,"Gemini API error "+code);}}
 static String network(Throwable error){
  if(error instanceof UnknownHostException)return I18n.t("Не удалось найти сервер — проверь интернет или DNS","Server host not found — check internet or DNS");
  if(error instanceof SocketTimeoutException)return I18n.t("Тайм-аут: слабый интернет или сервер не ответил","Timeout: slow connection or server did not respond");
  if(error instanceof ConnectException||error instanceof NoRouteToHostException)return I18n.t("Не удалось соединиться с сервером — проверь интернет","Could not connect to server — check internet");
  if(error instanceof SSLException)return I18n.t("Ошибка защищённого соединения с сервером","Secure TLS connection error");
  if(error instanceof SocketException)return I18n.t("Соединение оборвалось — проверь интернет","Connection dropped — check internet");
  if("Excerpt timestamps out of range".equals(error.getMessage()))return I18n.t("Модель вернула неверные таймкоды — автопропуск не применён","Model returned invalid timestamps — auto-skip not applied");
  String text=error.getMessage();if(text!=null&&text.startsWith("Incomplete analysis "))return I18n.t("Модель вернула неполный ответ ("+text.substring("Incomplete analysis ".length()).replaceAll("[^A-Z_]","")+"); готовые отметки сохранены","Model returned incomplete output ("+text.substring("Incomplete analysis ".length()).replaceAll("[^A-Z_]","")+"); saved ready marks");if("Invalid discovery time scale".equals(text))return I18n.t("Модель вернула неверный масштаб времени — фрагмент не подтверждён","Model returned invalid time scale — clip not confirmed");if("Video too large".equals(text))return I18n.t("Файл больше 80 МБ — анализ не выполнен","File exceeds 80 MB — skipped");if("Video processing failed".equals(text))return I18n.t("Google не смог обработать формат этого видео","Google could not process this video format");
  if(text!=null&&text.matches("File (upload start|upload|processing status) HTTP [0-9]{3}"))return api(Integer.parseInt(text.substring(text.length()-3)));
  return error instanceof IOException?I18n.t("Не удалось загрузить или обработать видео","Failed to upload or process video"):I18n.t("Не удалось разобрать результат анализа","Could not parse analysis result");
 }
}
