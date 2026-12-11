package com.skyborn.forager.paper.community;
import java.math.BigInteger;
import java.util.Map;
/** Exact normalized credit. Requirements are small, so an LCM gives integer units. */
public final class ContributionPolicy {
    private ContributionPolicy() {
    }
    public static long scale(Map<String,Integer> requirements) {
        long lcm=1;
        for (int required : requirements.values()) {
            if(required<=0) throw new IllegalArgumentException("Positive quantities required");
            lcm=Math.multiplyExact(lcm/BigInteger.valueOf(lcm).gcd(BigInteger.valueOf(required)).longValueExact(),required);
        }
        return lcm;
    }
    public static long credit(Map<String,Integer> requirements, Map<String,Integer> donations) {
        long unit=scale(requirements), result=0;
        for (var e:requirements.entrySet()) result=Math.addExact(result,Math.multiplyExact(unit/e.getValue(),Math.min(e.getValue(),Math.max(0,donations.getOrDefault(e.getKey(),0)))));
        return result;
    }
    public static long threshold(Map<String,Integer> r, int percent) {
        long total=Math.multiplyExact(scale(r),r.size());
        return (Math.multiplyExact(total,percent)+99)/100;
    }
    public static int accepted(Map<String,Integer> r, Map<String,Integer> totals, Map<String,Integer> player, int qualified, int participants, int percent, String material, int requested) {
        if(participants<1 || percent<1 || participants*percent>100) throw new IllegalArgumentException("Impossible participation policy");
        if(!r.containsKey(material)) return 0;
        long scale=scale(r), total=scale*r.size(), step=scale/r.get(material), min=threshold(r,percent);
        long own=credit(r,player), used=credit(r,totals);
        int amount=Math.min(Math.max(0,requested),r.get(material)-totals.getOrDefault(material,0));
        // Reserve entire threshold shares for OTHER not-yet-qualified explorers.
        int slots=Math.max(0,participants-qualified-(own<min?1:0));
        long available=total-used-slots*min;
        return (int)Math.max(0,Math.min(amount,available/step));
    }
}
