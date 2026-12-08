package com.naufalfarma.pos;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Build;
import android.util.Base64;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

@CapacitorPlugin(
    name = "ThermalPrinter",
    permissions = {
        @Permission(alias = "bluetoothConnect", strings = { Manifest.permission.BLUETOOTH_CONNECT })
    }
)
public class ThermalPrinterPlugin extends Plugin {
    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    @PluginMethod
    public void listPairedDevices(PluginCall call) {
        if (needsConnectPermission()) {
            requestPermissionForAlias("bluetoothConnect", call, "handleListPermission");
            return;
        }
        listDevices(call);
    }

    @PermissionCallback
    private void handleListPermission(PluginCall call) {
        if (getPermissionState("bluetoothConnect") != PermissionState.GRANTED) {
            call.reject("Izin Bluetooth diperlukan untuk melihat printer yang sudah dipasangkan");
            return;
        }
        listDevices(call);
    }

    private void listDevices(PluginCall call) {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                call.reject("Perangkat ini tidak mendukung Bluetooth");
                return;
            }
            if (!adapter.isEnabled()) {
                call.reject("Aktifkan Bluetooth terlebih dahulu");
                return;
            }
            JSArray devices = new JSArray();
            Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            for (BluetoothDevice device : bonded) {
                JSObject item = new JSObject();
                item.put("name", device.getName() == null ? "Printer Bluetooth" : device.getName());
                item.put("address", device.getAddress());
                devices.put(item);
            }
            JSObject result = new JSObject();
            result.put("devices", devices);
            call.resolve(result);
        } catch (SecurityException error) {
            call.reject("Izin Bluetooth belum diberikan", error);
        } catch (Exception error) {
            call.reject("Gagal membaca perangkat Bluetooth: " + error.getMessage(), error);
        }
    }

    @PluginMethod
    public void print(PluginCall call) {
        if (needsConnectPermission()) {
            requestPermissionForAlias("bluetoothConnect", call, "handlePrintPermission");
            return;
        }
        printBytes(call);
    }

    @PermissionCallback
    private void handlePrintPermission(PluginCall call) {
        if (getPermissionState("bluetoothConnect") != PermissionState.GRANTED) {
            call.reject("Izin Bluetooth diperlukan untuk mencetak");
            return;
        }
        printBytes(call);
    }

    private boolean needsConnectPermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            && getPermissionState("bluetoothConnect") != PermissionState.GRANTED;
    }

    private void printBytes(PluginCall call) {
        final String address = call.getString("address");
        final String base64 = call.getString("base64");
        if (address == null || address.trim().isEmpty() || base64 == null || base64.isEmpty()) {
            call.reject("Alamat printer atau data cetak kosong");
            return;
        }
        final byte[] data;
        try {
            data = Base64.decode(base64, Base64.DEFAULT);
        } catch (IllegalArgumentException error) {
            call.reject("Data cetak tidak valid", error);
            return;
        }
        new Thread(() -> {
            BluetoothSocket socket = null;
            try {
                BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                if (adapter == null || !adapter.isEnabled()) {
                    call.reject("Bluetooth tidak aktif");
                    return;
                }
                BluetoothDevice device = adapter.getRemoteDevice(address);
                boolean paired = false;
                for (BluetoothDevice bonded : adapter.getBondedDevices()) {
                    if (address.equalsIgnoreCase(bonded.getAddress())) {
                        paired = true;
                        break;
                    }
                }
                if (!paired) {
                    call.reject("Printer belum dipasangkan. Pasangkan melalui Pengaturan Bluetooth Android.");
                    return;
                }
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID);
                socket.connect();
                OutputStream output = socket.getOutputStream();
                output.write(data);
                output.flush();
                JSObject result = new JSObject();
                result.put("printed", true);
                result.put("printer", device.getName() == null ? address : device.getName());
                call.resolve(result);
            } catch (SecurityException error) {
                call.reject("Izin Bluetooth tidak tersedia", error);
            } catch (Exception error) {
                call.reject("Gagal mencetak. Pastikan printer ESC/POS aktif dan sudah dipasangkan: " + error.getMessage(), error);
            } finally {
                if (socket != null) {
                    try { socket.close(); } catch (Exception ignored) {}
                }
            }
        }, "NaufalThermalPrint").start();
    }
}
