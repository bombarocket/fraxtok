package dev.aiskip;
import java.util.*;

/** Private notes about people, keyed by @handle. Stored only on the phone, shown next to the handle on their profile. */
final class Notes {
 private Notes(){}
 static final int MAX=60;

 static String get(String handle){if(Bridge.prefs==null||handle==null)return null;String n=Bridge.prefs.getString("note_"+handle,null);return n==null||n.isEmpty()?null:n;}

 /** Empty text deletes the note. Returns false when the handle is not valid. */
 static boolean set(String rawHandle,String text){
  String h=Badges.handleOf(rawHandle.trim().startsWith("@")?rawHandle:"@"+rawHandle.trim());if(h==null||Bridge.prefs==null)return false;
  String t=clean(text);Set<String> all=new TreeSet<>(Bridge.prefs.getStringSet("note_handles",new HashSet<>()));
  if(t.isEmpty()){all.remove(h);Bridge.prefs.edit().remove("note_"+h).putStringSet("note_handles",all).apply();}
  else{all.add(h);Bridge.prefs.edit().putString("note_"+h,t).putStringSet("note_handles",all).apply();}
  return true;
 }

 static List<String> handles(){return Bridge.prefs==null?new ArrayList<>():new ArrayList<>(new TreeSet<>(Bridge.prefs.getStringSet("note_handles",new HashSet<>())));}

 /** One line, no control characters, at most MAX characters. */
 static String clean(String s){if(s==null)return "";s=s.replaceAll("[\\p{Cntrl}]"," ").replaceAll("\\s+"," ").trim();return s.length()>MAX?s.substring(0,MAX):s;}
}
