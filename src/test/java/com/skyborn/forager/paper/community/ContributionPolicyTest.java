package com.skyborn.forager.paper.community;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ContributionPolicyTest {
 @Test void preservesTenPercentForEachRemainingExplorer(){var r=Map.of("paper",256,"compass",32,"relic",128,"copper",512);Map<String,Integer> t=new HashMap<>(),own=new HashMap<>();for(String id:List.of("paper","compass","relic","copper")){int n=ContributionPolicy.accepted(r,t,own,ContributionPolicy.credit(r,own)>=ContributionPolicy.threshold(r,10)?1:0,3,10,id,10000);t.merge(id,n,Integer::sum);own.merge(id,n,Integer::sum);}long total=ContributionPolicy.scale(r)*r.size();assertTrue(total-ContributionPolicy.credit(r,t)>=2*ContributionPolicy.threshold(r,10));assertEquals(102,t.get("copper"));}
 @Test void cheapWitnessDoesNotQualify(){var r=Map.of("paper",256,"compass",32,"relic",128,"copper",512);assertTrue(ContributionPolicy.credit(r,Map.of("paper",1))<ContributionPolicy.threshold(r,10));}
 @Test void fullRequirementIsEqualShareRegardlessOfPrice(){var r=Map.of("paper",256,"compass",32,"relic",128,"copper",512);assertEquals(ContributionPolicy.credit(r,Map.of("paper",256)),ContributionPolicy.credit(r,Map.of("compass",32)));}
 @Test void exactBoundaryCountsAndClamps(){var r=Map.of("a",100,"b",100);assertEquals(ContributionPolicy.threshold(r,10),ContributionPolicy.credit(r,Map.of("a",20)));assertEquals(0,ContributionPolicy.accepted(r,Map.of("a",100),Map.of(),0,3,10,"a",1));assertEquals(0,ContributionPolicy.accepted(r,Map.of(),Map.of(),0,3,10,"a",-1));}
 @Test void rejectsImpossibleConfiguration(){assertThrows(IllegalArgumentException.class,()->ContributionPolicy.accepted(Map.of("a",10),Map.of(),Map.of(),0,11,10,"a",1));}
}
