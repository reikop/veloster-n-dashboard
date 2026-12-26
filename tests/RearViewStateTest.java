package com.veloster.vehicle;

public class RearViewStateTest {
    public static void main(String[] args){
        Telemetry data=new Telemetry();
        assert !data.rearCamera()&&!data.factoryView();
        data.rearPreview(true);
        assert data.rearCamera()&&!data.factoryView();
        data.rearView(1);
        assert data.rearCamera()&&data.factoryView();
        data.rearPreview(false);
        assert data.rearCamera()&&data.factoryView();
        data.rearView(0);
        assert !data.rearCamera()&&!data.factoryView();
        for(int view=1;view<=5;view++){
            data.rearView(view);
            assert data.factoryView();
        }
    }
}
