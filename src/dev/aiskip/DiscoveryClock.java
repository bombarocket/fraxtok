package dev.aiskip;
/** Detect impossible sub-second promo intervals that the playback policy cannot use. */
final class DiscoveryClock {
 static boolean invalid(double start,double end,double duration){return !Double.isFinite(start)||!Double.isFinite(end)||end<=start||start<0||end>duration+.3||duration>8&&end-start<.8;}
}
