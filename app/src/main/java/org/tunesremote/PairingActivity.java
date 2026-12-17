/*
    TunesRemote++ - https://github.com/BruninTech/TunesRemote-PlusPlus
    
    Copyright (C) 2008 Jeffrey Sharkey, http://jsharkey.org/
    Copyright (C) 2010 TunesRemote+, http://code.google.com/p/tunesremote-plus/
    Copyright (C) 2026 BruninTech, https://github.com/BruninTech/TunesRemote-PlusPlus
    
    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.
    
    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.
    
    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
    
    The Initial Developer of the Original Code is Jeffrey Sharkey.
    Portions created by Jeffrey Sharkey are
    Copyright (C) 2008. Jeffrey Sharkey, http://jsharkey.org/
    All Rights Reserved.
 */

package org.tunesremote;

import java.util.Hashtable;
import java.util.UUID;

import javax.jmdns.ServiceInfo;

import org.tunesremote.daap.PairingServer;
import org.tunesremote.util.ThreadExecutor;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.provider.Settings;
import android.util.Log;

public class PairingActivity extends Activity {

   public final static String TAG = PairingActivity.class.toString();
   private static final String PREFS_NAME = "pairing";
   private static final String PREF_DEVICE_ID = "device_id";
   private static final String INVALID_ANDROID_ID = "9774d56d682e549c";

   private volatile PairingServer pairingServer;
   private ServiceInfo pairservice;
   private String address, library;

   public Handler paired = new Handler() {
      @Override
      public void handleMessage(Message msg) {

         // someone has paired with us, so try returning with result
         // also be sure to pack along the pairing code used

         Intent packed = new Intent();
         packed.putExtra(BackendService.EXTRA_ADDRESS, address);
         packed.putExtra(BackendService.EXTRA_LIBRARY, library);
         packed.putExtra(BackendService.EXTRA_CODE, (String) msg.obj);
         setResult(Activity.RESULT_OK, packed);
         finish();

      }
   };

   @Override
   public void onCreate(Bundle savedInstanceState) {
      super.onCreate(savedInstanceState);

      // show dialog to user, explaining what happens next
      setContentView(R.layout.act_pairing);
      Log.d(TAG, "Begin pairing process...");

      this.address = this.getIntent().getStringExtra(BackendService.EXTRA_ADDRESS);
      this.library = this.getIntent().getStringExtra(BackendService.EXTRA_LIBRARY);

      // this activity should start the pairing service
      // the pairing server will report to us when someone tries pairing
      pairingServer = new PairingServer(paired);

      final Hashtable<String, String> values = new Hashtable<String, String>();
      values.put("DvNm", Build.MODEL);
      values.put("RemV", "10000");
      values.put("DvTy", Build.MANUFACTURER);
      values.put("RemN", "Android Remote");
      values.put("txtvers", "1");
      values.put("Pair", "0000000000000001");

      String deviceId = getOrCreateDeviceId();

      // NOTE: this "Pair" above is *not* the guid--we generate and return that
      // in PairingServer
      pairservice = ServiceInfo.create(LibraryActivity.REMOTE_TYPE, deviceId, PairingServer.PORT, 0, 0, values);
   }

   @SuppressLint("HardwareIds")
   private String getOrCreateDeviceId() {
      try {
         String androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
         if (androidId != null) {
            androidId = androidId.trim();
            if (!androidId.isEmpty() && !INVALID_ANDROID_ID.equalsIgnoreCase(androidId)) {
               return androidId;
            }
         }
      } catch (Exception ex) {
         Log.w(TAG, ex);
      }

      try {
         SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
         String storedId = prefs.getString(PREF_DEVICE_ID, null);
         if (storedId != null && !storedId.trim().isEmpty()) {
            return storedId;
         }
         String generatedId = UUID.randomUUID().toString();
         prefs.edit().putString(PREF_DEVICE_ID, generatedId).apply();
         return generatedId;
      } catch (Exception ex) {
         Log.w(TAG, ex);
         return UUID.randomUUID().toString();
      }
   }

   @Override
   public void onStart() {
      super.onStart();

      ThreadExecutor.runTask(new Runnable() {
         public void run() {
            try {
               Log.i(TAG, "Starting PairingServer...");
               pairingServer.start();
               LibraryActivity.getZeroConf().registerService(pairservice);
            } catch (Exception ex) {
               Log.w(TAG, ex);
            }
         }
      });

   }

   @Override
   public void onStop() {
      super.onStop();

      ThreadExecutor.runTask(new Runnable() {
         public void run() {
            try {
               Log.i(TAG, "Stopping PairingServer...");
               pairingServer.destroy();
               pairingServer = null;
               LibraryActivity.getZeroConf().unregisterService(pairservice);
            } catch (Exception e) {
               Log.e(TAG, "Pairing OnStop:" + e.getMessage());
            }
         }
      });

   }

}
