package com.veloster.vehicle;

/** Check the generated index against the encoded rings, not a second set of hand-written boxes. */
public final class TaxiZoneIndexTest {
    public static void main(String[] args) {
        assert !TaxiZones.ready();
        TaxiZones.polyline("??");  // The circuit screen can decode its own paths before any GPS fix.
        assert !TaxiZones.ready();
        assert TaxiZones.at(0,0)==-1 && TaxiZones.at(35.6762,139.6503)==-1 && !TaxiZones.ready();

        int[] boxes=TaxiZoneData.BOXES;
        int stride=TaxiZoneData.STRIDE, previous=-1;
        assert boxes.length%stride==0;
        for(int b=0;b<boxes.length;b+=stride){
            int z=boxes[b];
            assert z==previous||z==previous+1;
            previous=z;
            assert TaxiZones.name(z).length()>0&&TaxiZones.tariff(z).length()>0;
            int[] ring=TaxiZones.polyline(TaxiZoneData.ring(b/stride));
            assert ring.length==2*boxes[b+5]&&ring.length>=6;
            int south=ring[0],north=ring[0],west=ring[1],east=ring[1];
            for(int k=2;k<ring.length;k+=2){
                south=Math.min(south,ring[k]); north=Math.max(north,ring[k]);
                west=Math.min(west,ring[k+1]); east=Math.max(east,ring[k+1]);
            }
            assert south==boxes[b+1]&&west==boxes[b+2]&&north==boxes[b+3]&&east==boxes[b+4];
            assert south>=TaxiZoneData.SOUTH&&north<=TaxiZoneData.NORTH;
            assert west>=TaxiZoneData.WEST&&east<=TaxiZoneData.EAST;
        }
        assert previous==TaxiZoneData.TARIFFS.length-1;

        // A previous Jeongseon lookup must not win over Gangneung on their overlapping border.
        for(int n=0;n<2;n++){
            assert TaxiZones.name(TaxiZones.at(37.3806,128.6609)).equals("정선군");
            assert TaxiZones.name(TaxiZones.at(37.58820,128.89293)).equals("강릉시");
            assert TaxiZones.name(TaxiZones.at(37.58820,128.89293)).equals("강릉시");
            assert TaxiZones.at(37.0,125.5)==-1;
            assert TaxiZones.name(TaxiZones.at(33.4996,126.5312)).equals("제주");
            assert TaxiZones.ready();
            TaxiZones.release();
            assert !TaxiZones.ready();
        }
        System.out.println("PASS taxi ring bounds, lookup order, distant fixes and release");
    }
}
