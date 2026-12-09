package edu.cpp.cafelocate.discovery.unit;

import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import edu.cpp.cafelocate.discovery.domain.strategy.*;
import edu.cpp.cafelocate.shared.model.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CafeSortStrategyTest {
    private CafeResult result(int id,String name,double miles) {
        return new CafeResult(new Cafe("node-"+id,name,new GeoPoint(0,0),null,null,null,Set.of()),miles);
    }
    @Test void nearestAndAlphabeticalHaveDeterministicTiesAndDoNotMutateInput() {
        var z=result(3,"Zebra",1); var a=result(2,"alpha",5); var b=result(1,"Alpha",5);
        var input=new ArrayList<>(List.of(a,z,b));
        var near=new NearestSortStrategy().sort(input); var alphabet=new AlphabeticalSortStrategy().sort(input);
        assertEquals(List.of(z,b,a),near); assertEquals(List.of(b,a,z),alphabet);
        assertEquals(List.of(a,z,b),input);
        assertThrows(UnsupportedOperationException.class,()->near.add(z));
        assertThrows(UnsupportedOperationException.class,()->alphabet.add(z));
    }
    @Test void bothStrategiesAcceptEmptyResults() {
        assertEquals(List.of(),new NearestSortStrategy().sort(List.of()));
        assertEquals(List.of(),new AlphabeticalSortStrategy().sort(List.of()));
    }
}
