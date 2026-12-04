package dev.aiskip;
import java.io.*;import org.json.*;
/** One bounded alternative representation for a broken/truncated native-video response. */
final class DiscoveryInput {
 static JSONObject request(String model,JSONObject encoded,File source,String prompt,double fps,double duration)throws Exception{
  if(Providers.external())return Engine.request(model,encoded,prompt,fps,-1,-1,duration);
  if(encoded.has("_compact")){JSONObject result=Engine.request(model,encoded,prompt,fps,-1,-1,duration);validate(result,duration);return result;}
  boolean alternate=false;JSONObject result=null;
  try{result=Engine.request(model,encoded,prompt,fps,-1,-1,duration);JSONArray segments=Engine.filterCandidates(result).getJSONArray("segments");for(int i=0;i<segments.length();i++){JSONObject s=segments.getJSONObject(i);double st=Engine.resolveTime(s.optDouble("start",Double.NaN),s.optString("start_mmss",""),duration),en=Engine.resolveTime(s.optDouble("end",Double.NaN),s.optString("end_mmss",""),duration);if(DiscoveryClock.invalid(st,en,duration)){alternate=true;break;}}}
  catch(IOException e){if(e.getMessage()!=null&&e.getMessage().startsWith("Incomplete analysis MAX_TOKENS"))alternate=true;else throw e;}
  if(!alternate)return result;
  TrafficGuard.check();JSONObject compact=CompactInput.build(source,false);Bridge.prefs.edit().putInt("discovery_representation_retries",Bridge.prefs.getInt("discovery_representation_retries",0)+1).apply();
  JSONObject corrected=Engine.request(model,compact,prompt+"\nThe native-video representation had an invalid time scale or truncated response. This CLIP now supplies its continuous original audio and actual FRAME timestamps in SECONDS. Fill start_mmss/end_mmss (MM:SS.s) and convert to total decimal seconds (60*min+sec; e.g. 01:30 = 90.0, NEVER 130.0). Keep one concise record per actual commercial occurrence.",fps,-1,-1,duration);validate(corrected,duration);return corrected;
 }
 static void validate(JSONObject result,double duration)throws Exception{JSONArray items=Engine.filterCandidates(result).getJSONArray("segments");for(int i=0;i<items.length();i++){JSONObject s=items.getJSONObject(i);double st=Engine.resolveTime(s.optDouble("start",Double.NaN),s.optString("start_mmss",""),duration),en=Engine.resolveTime(s.optDouble("end",Double.NaN),s.optString("end_mmss",""),duration);if(DiscoveryClock.invalid(st,en,duration))throw new IOException("Invalid discovery time scale");}}
}
