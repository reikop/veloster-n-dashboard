import com.veloster.vehicle.TaxiMeter;

public final class TaxiMeterTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    /** Runs the meter at a constant speed for the given seconds in 100 ms steps. */
    private static void drive(TaxiMeter m, float kmh, double seconds, int hour) {
        for (int i = 0; i < Math.round(seconds * 10); i++) m.update(kmh, 100, hour);
    }

    public static void main(String[] args) {
        TaxiMeter launch = new TaxiMeter();
        check(launch.startOnLaunch(23,1000L) && launch.state()==TaxiMeter.HIRED
            && launch.startWall()==1000 && launch.baseCharged()==6700,"launch starts night ride before movement");
        launch.update(Float.NaN,100,23);
        check(launch.elapsedMs()==0,"no time charged for missing speed");
        drive(launch,0,10,23);
        check(launch.slowMs()==10000 && launch.elapsedMs()==10000 && launch.distanceKm()==0,
            "standstill from launch counts without visiting the meter");
        check(!launch.startOnLaunch(12,12000L) && launch.elapsedMs()==10000 && launch.startWall()==1000,
            "recreating the dashboard does not restart the ride");
        launch.stop(13000L);
        check(!launch.startOnLaunch(12,14000L) && launch.state()==TaxiMeter.PAID,"keep receipt");
        launch.reset();
        check(!launch.startOnLaunch(12,15000L) && launch.state()==TaxiMeter.VACANT,"manual reset sticks");
        TaxiMeter off = new TaxiMeter();
        off.cycleAvailability();off.cycleAvailability();
        check(!off.startOnLaunch(12,1000L)&&off.state()==TaxiMeter.OFF_DUTY,"keep off duty");
        TaxiMeter m = new TaxiMeter();
        check(m.state() == TaxiMeter.VACANT && m.fare() == 0, "vacant shows no fare");
        m.update(60, 100, 12);
        check(m.distanceKm() == 0, "vacant meter does not run");
        int[] hours={12,22,23,0,2,4}, bases={4800,5800,6700,6700,5800,4800};
        for(int i=0;i<hours.length;i++)check(m.startingFare(hours[i])==bases[i],"waiting fare follows night bands");
        check(m.fare()==0&&m.baseCharged()==0&&m.elapsedMs()==0&&m.startWall()==0,"preview does not charge or start");
        for(String area:new String[]{"서울","부산","대구","인천","광주","대전","울산","경기","강원","충북","충남","전북","전남","경북","경남","제주","세종"})
         for(int region:new int[]{TaxiMeter.KOREA,TaxiMeter.JAPAN})for(int manual=0;manual<2;manual++)for(int hour=0;hour<24;hour++){
          TaxiMeter preview=new TaxiMeter();preview.setArea(area);preview.setRegion(region);
          if(manual==1)preview.toggleOutOfCity();
          int starting=preview.startingFare(hour);
          check(preview.state()==TaxiMeter.VACANT&&preview.fare()==0,"reading starting fare is side-effect free");
          preview.start(hour,1000L);
          check(preview.fare()==starting&&preview.baseCharged()==starting,"preview matches the actual departure fare");
         }

        TaxiMeter pickup = new TaxiMeter();
        pickup.cycleAvailability();
        check(!pickup.autoStart(50,12), "pickup movement does not start a trip");
        drive(pickup,50,120,12);
        pickup.stop();
        check(pickup.state() == TaxiMeter.RESERVED && pickup.distanceKm() == 0 && pickup.elapsedMs() == 0
            && pickup.fare() == 0 && pickup.receiptNo() == 0, "reservation is not a paid ride");
        pickup.cycleAvailability();
        check(pickup.state() == TaxiMeter.OFF_DUTY && !pickup.autoStart(0,12)
            && !pickup.autoStart(50,12), "off duty stays idle after stopping and moving again");
        drive(pickup,50,120,12);
        pickup.stop();
        pickup.setRegion(TaxiMeter.JAPAN);
        check(pickup.state() == TaxiMeter.OFF_DUTY && pickup.distanceKm() == 0 && pickup.elapsedMs() == 0
            && pickup.fare() == 0 && pickup.receiptNo() == 0, "off duty cannot accumulate a fare in either region");
        pickup.setRegion(TaxiMeter.KOREA);
        pickup.cycleAvailability();
        check(pickup.state() == TaxiMeter.VACANT && !pickup.autoStart(40,12), "return to vacant in motion");
        check(!pickup.autoStart(0,12) && pickup.autoStart(20,12), "normal auto-start resumes after a stop");
        pickup.reset();
        pickup.cycleAvailability();
        pickup.setRegion(TaxiMeter.JAPAN);
        check(!pickup.autoStart(0,12) && !pickup.autoStart(35,12) && pickup.fare() == 0, "pickup survives KR/JP");
        pickup.start(12,1000L);
        pickup.cycleAvailability();
        check(pickup.state() == TaxiMeter.HIRED && pickup.fare() == 500, "manual start from reserved");
        pickup.setRegion(TaxiMeter.KOREA);
        pickup.stop(3000L);
        pickup.cycleAvailability();
        check(pickup.state() == TaxiMeter.PAID && pickup.fare() == 4800 && pickup.receiptNo() == 1,
            "availability sign cannot change the receipt");
        pickup.reset();
        pickup.cycleAvailability();
        pickup.reset();
        check(pickup.state() == TaxiMeter.VACANT, "vacant key also clears a reservation");
        pickup.cycleAvailability();
        pickup.cycleAvailability();
        pickup.reset();
        check(pickup.state() == TaxiMeter.VACANT, "vacant key ends off duty");

        m.start(12);
        check(m.fare() == 4800, "day base fare 4,800");
        drive(m, 60, 96, 12);                       // 1,600 m at 60 km/h: still the base fare
        check(m.fare() == 4800 && Math.abs(m.distanceKm() - 1.6) < 0.01, "base covers 1.6 km: " + m.fare());
        drive(m, 60, 131 / (60 / 3.6), 12);          // one more 131 m step (plus rounding slack)
        drive(m, 60, 0.2, 12);
        check(m.fare() == 4900, "100 won per 131 m after the base: " + m.fare());

        TaxiMeter slow = new TaxiMeter();
        slow.start(12);
        drive(slow, 0, 1600 / 131.0 * 30, 12);      // standing still: base distance in time (about 6 min 6 s)
        drive(slow, 0, 30.2, 12);                   // then 30 s more
        check(slow.fare() == 4900 && slow.distanceKm() == 0, "100 won per 30 s below 15.72 km/h: " + slow.fare());
        check(slow.slowMs() > 360000, "slow time counted");

        TaxiMeter fast = new TaxiMeter();
        fast.start(12);
        drive(fast, 20, 60, 12);                    // above 15.72 km/h only distance counts: 333 m
        check(Math.abs(fast.distanceKm() - 0.333) < 0.002 && fast.slowMs() == 0, "distance mode above the slow limit");

        TaxiMeter night = new TaxiMeter();
        night.start(23);
        check(night.fare() == 6700, "23-02 h base fare +40 % = 6,700: " + night.fare());
        night.reset(); night.start(22);
        check(night.fare() == 5800, "22-23 h base fare +20 % = 5,800: " + night.fare());
        check(TaxiMeter.nightRate(3) == 0.2f && TaxiMeter.nightRate(1) == 0.4f && TaxiMeter.nightRate(4) == 0f && TaxiMeter.nightRate(21) == 0f, "night hours");

        TaxiMeter out = new TaxiMeter();
        out.toggleOutOfCity();
        out.start(12);
        check(out.fare() == 5800 && out.outOfCity(), "out-of-city +20 %: " + out.fare());

        m.stop();
        int held = m.fare();
        drive(m, 60, 60, 12);
        check(m.state() == TaxiMeter.PAID && m.fare() == held, "paid meter holds the fare");
        m.reset();
        check(m.state() == TaxiMeter.VACANT && m.fare() == 0 && m.distanceKm() == 0, "reset to vacant");

        TaxiMeter gap = new TaxiMeter();
        gap.start(12);
        gap.update(60, 5000, 12);
        gap.update(Float.NaN, 100, 12);
        check(gap.distanceKm() == 0 && gap.elapsedMs() == 0, "long gaps and unknown speed pause the meter");

        // Tokyo tariff: 500 yen for 1.096 km, 100 yen per 255 m, per 95 s at 10 km/h or below, night +20 % by shorter steps.
        TaxiMeter jp = new TaxiMeter();
        check(jp.setRegion(TaxiMeter.JAPAN) && jp.region() == TaxiMeter.JAPAN, "switch to Japan");
        jp.start(12, 1000L);
        check(jp.fare() == 500, "Tokyo base 500 yen: " + jp.fare());
        drive(jp, 36, 1096 / 10.0, 12);                 // 1,096 m at 10 m/s
        check(jp.fare() == 500, "base covers 1.096 km: " + jp.fare());
        drive(jp, 36, 25.6, 12);                        // 256 m more
        check(jp.fare() == 600, "100 yen per 255 m: " + jp.fare());
        TaxiMeter jpSlow = new TaxiMeter(); jpSlow.setRegion(TaxiMeter.JAPAN); jpSlow.start(12);
        drive(jpSlow, 5, 1096 / 255.0 * 95 + 95.5, 12); // base equivalent in time, then 95 s more
        check(jpSlow.fare() == 600, "100 yen per 95 s at 10 km/h or below: " + jpSlow.fare());
        TaxiMeter jpNight = new TaxiMeter(); jpNight.setRegion(TaxiMeter.JAPAN); jpNight.start(23);
        check(jpNight.fare() == 600, "late night base 500 x 1.2 = 600: " + jpNight.fare());
        drive(jpNight, 36, 1096 / 10.0 + 21.5, 23);     // 1,096 m + 215 m (255 / 1.2 = 212.5 m step)
        check(jpNight.fare() == 700, "late night steps of 212.5 m: " + jpNight.fare());
        jpNight.toggleOutOfCity();
        check(jpNight.rate(23) == 0.2f, "Japan: manual 割増 and night do not stack");
        jp.stop(5000L);
        check(jp.receiptNo() == 1, "receipt number counts paid rides");
        check(jp.startWall() == 1000L && jp.endWall() == 5000L && jp.baseCharged() == 500 && jp.stepsCharged() == 100, "receipt figures");
        // Both tariffs accrue before the first switch, and keep their own partial steps when hidden.
        TaxiMeter busy = new TaxiMeter();
        busy.start(12, 1000L);
        drive(busy, 36, 200, 12);
        check(busy.fare() == 5100 && busy.steps() == 3, "Seoul at 2 km");
        float nextWon = busy.toNextStepM();
        check(busy.setRegion(TaxiMeter.JAPAN) && busy.state() == TaxiMeter.HIRED
            && busy.fare() == 800 && busy.steps() == 3, "Tokyo has already counted the same 2 km");
        float nextYen = busy.toNextStepM();
        busy.setRegion(TaxiMeter.KOREA);
        check(busy.toNextStepM() == nextWon, "won step survives switching");
        busy.setRegion(TaxiMeter.JAPAN);
        check(busy.toNextStepM() == nextYen, "yen step survives switching");
        // 12 km/h counts by time in Seoul, by distance in Tokyo.
        drive(busy, 12, 90, 12);
        busy.update(Float.NaN, 100, 12);
        busy.update(36, 3000, 12);
        check(busy.fare() == 900 && busy.slowMs() == 0 && busy.elapsedMs() == 290000
            && Math.abs(busy.distanceKm() - 2.3) < .001, "Tokyo distance and one shared clock");
        busy.stop(291000L);
        busy.setRegion(TaxiMeter.KOREA);
        check(busy.state() == TaxiMeter.PAID && busy.fare() == 5400 && busy.slowMs() == 90000
            && busy.baseCharged() == 4800 && busy.stepsCharged() == 600, "Korean fare accrued while Japan was displayed");
        check(busy.receiptNo() == 1 && busy.startWall() == 1000 && busy.endWall() == 291000, "one paid trip");
        busy.setRegion(TaxiMeter.JAPAN);
        drive(busy, 60, 30, 12);
        check(busy.fare() == 900 && busy.baseCharged() == 500 && busy.stepsCharged() == 400
            && busy.receiptNo() == 1 && !busy.autoStart(50,12), "paid fares remain frozen");
        check(!busy.autoStart(0,12) && busy.autoStart(10,23) && busy.fare() == 600, "next trip starts from Japan");
        busy.setRegion(TaxiMeter.KOREA);
        check(busy.fare() == 6700 && busy.elapsedMs() == 0 && busy.slowMs() == 0, "shared restart at Seoul night rate");
        busy.reset();
        busy.setRegion(TaxiMeter.JAPAN);
        check(busy.state() == TaxiMeter.VACANT && busy.fare() == 0 && busy.startWall() == 0 && busy.steps() == 0,
            "clearing either view clears the trip");

        check(TaxiMeter.horseStepMs(.9f)==0 && TaxiMeter.horseStepMs(Float.NaN)==0 &&
              TaxiMeter.horseStepMs(Float.POSITIVE_INFINITY)==0, "horse stands without valid motion");
        check(TaxiMeter.horseStepMs(1)==400 && TaxiMeter.horseStepMs(10)==300 &&
              TaxiMeter.horseStepMs(30)==200 && TaxiMeter.horseStepMs(80)==100 &&
              TaxiMeter.horseStepMs(200)==100, "four speed ranges up to the original frame rate");
        System.out.println("PASS: taxi meter base, distance, time, night, out-of-city, payment and pauses");
    }
}
