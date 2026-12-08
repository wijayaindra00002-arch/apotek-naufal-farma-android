package com.naufalfarma.pos;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.JSObject;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
@CapacitorPlugin(name = "GoogleCodeScanner")
public class GoogleCodeScannerPlugin extends Plugin {
 @PluginMethod public void scan(PluginCall call) {
  GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).build();
  GmsBarcodeScanner scanner = GmsBarcodeScanning.getClient(getActivity(), options);
  scanner.startScan().addOnSuccessListener(barcode -> {
   String value=barcode.getRawValue();
   if(value==null||value.trim().isEmpty()){call.reject("Barcode kosong atau tidak terbaca");return;}
   JSObject result=new JSObject();result.put("rawValue",value);result.put("format",barcode.getFormat());call.resolve(result);
  }).addOnCanceledListener(() -> call.reject("Pemindaian dibatalkan"))
    .addOnFailureListener(error -> call.reject("Google Code Scanner: "+error.getMessage(),error));
 }
}