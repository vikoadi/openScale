package com.health.openscale.core.bluetooth;

import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;

import com.health.openscale.core.OpenScale;
import com.health.openscale.core.datatypes.ScaleMeasurement;
import com.health.openscale.core.datatypes.ScaleUser;
import com.health.openscale.core.utils.Converters;
import com.welie.blessed.BluetoothCentralManager;
import com.welie.blessed.BluetoothCentralManagerCallback;
import com.welie.blessed.BluetoothPeripheral;

import org.jetbrains.annotations.NotNull;

import java.util.LinkedList;
import java.util.List;

import timber.log.Timber;

public class BluetoothVTrumpScale extends BluetoothCommunication {

    private BluetoothCentralManager central;
    private final BluetoothCentralManagerCallback btCallback = new BluetoothCentralManagerCallback() {
        @Override
        public void onDiscoveredPeripheral(@NotNull BluetoothPeripheral peripheral, @NotNull ScanResult scanResult) {
            SparseArray<byte[]> manufacturerSpecificData = scanResult.getScanRecord().getManufacturerSpecificData();
            byte[] weightBytes = manufacturerSpecificData.valueAt(0);

            final byte ctrlByte = weightBytes[6];
            byte[] scanRecord= scanResult.getScanRecord().getBytes();

            int manufacturerId=0;
            if (manufacturerSpecificData.size() > 0) {
                manufacturerId = manufacturerSpecificData.keyAt(0);
                byte[] manufacturerValue= manufacturerSpecificData.valueAt(0);
            } else {
                Timber.d("No manufacturer specific data found.");
            }

            final boolean isStabilized = (manufacturerId & 0xFF)==224;
            //final boolean isOneDecimal = isBitSet(ctrlByte, 0);
            final boolean isOneDecimal = false; //TODO: need to parse what happens when weight are over than two digits

            if (isStabilized) {
                Timber.d(scanResult.getScanRecord().toString());
                float weight;

                weight = (float) (((scanRecord[7] & 0xFF) << 8) | (scanRecord[8] & 0xFF)) / 10.0f;
                if (!isOneDecimal) {
                    weight /= 10.0;
                }

                Timber.d("Got weight: %f", weight);

                final ScaleUser selectedUser = OpenScale.getInstance().getSelectedScaleUser();
                ScaleMeasurement scaleBtData = new ScaleMeasurement();

                scaleBtData.setWeight(Converters.toKilogram(weight, selectedUser.getScaleUnit()));
                addScaleMeasurement(scaleBtData);

                disconnect();
            }
        }
    };

    public BluetoothVTrumpScale(Context context) {
        super(context);
        central = new BluetoothCentralManager(context, btCallback, new Handler(Looper.getMainLooper()));
    }

    @Override
    public void connect(String macAddress) {
        Timber.d("Mac address: %s", macAddress);
        List<ScanFilter> filters = new LinkedList<ScanFilter>();

        ScanFilter.Builder b = new ScanFilter.Builder();
        b.setDeviceAddress(macAddress);

        b.setDeviceName("da");
        filters.add(b.build());

        central.scanForPeripheralsUsingFilters(filters);
    }

    @Override
    public void disconnect() {
        if (central != null)
            central.stopScan();
        central = null;
        super.disconnect();
    }

    @Override
    public String driverName() {
        return "VTrump Scale";
    }

    @Override
    protected boolean onNextStep(int stepNr) {
        return false;
    }
}
