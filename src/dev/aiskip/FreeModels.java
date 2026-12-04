package dev.aiskip;
import java.util.*;
/** Explicit free-tier choices from the user's AI Studio quota table, not a price guess. */
public final class FreeModels {
 public static final String[] GOOGLE={"gemini-3.1-flash-lite","gemini-3.5-flash-lite","gemini-3.5-flash","gemini-3.6-flash","gemini-3.7-flash","gemini-3.8-flash","gemini-3-flash-preview"};
 public static boolean google(String id){return Arrays.asList(GOOGLE).contains(id);}
 public static int rpm(String id){return id.equals("gemini-3.1-flash-lite")||id.equals("gemini-3.5-flash-lite")?15:5;}
 public static int rpd(String id){return id.equals("gemini-3.1-flash-lite")||id.equals("gemini-3.5-flash-lite")?500:20;}
 public static List<String> order(String preferred,boolean automatic){LinkedHashSet<String> order=new LinkedHashSet<>();if(google(preferred))order.add(preferred);if(automatic)Collections.addAll(order,GOOGLE);return new ArrayList<>(order);}
}
