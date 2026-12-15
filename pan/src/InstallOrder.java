package com.veloster.dashboard;

import com.veloster.carplayhub.usb.UsbBundle;
import java.util.Collections;
import java.util.List;

/** The dashboard owns this transaction, so My Apps must finish before our process is replaced. */
final class InstallOrder {
    static void selfLast(List<UsbBundle.App> apps,List<Integer> installed){
        if(apps.size()==2&&UsbBundle.DASHBOARD.equals(apps.get(0).packageName)){
            Collections.swap(apps,0,1);
            Collections.swap(installed,0,1);
        }
    }
}
