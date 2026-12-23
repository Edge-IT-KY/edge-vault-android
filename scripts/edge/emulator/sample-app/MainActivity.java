package com.edgeitky.testshop;

import android.app.Activity;
import android.credentials.CreateCredentialException;
import android.credentials.CreateCredentialRequest;
import android.credentials.CreateCredentialResponse;
import android.credentials.CredentialManager;
import android.credentials.CredentialOption;
import android.credentials.GetCredentialException;
import android.credentials.GetCredentialRequest;
import android.credentials.GetCredentialResponse;
import android.os.Build;
import android.os.Bundle;
import android.os.OutcomeReceiver;
import android.text.InputType;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.autofill.AutofillManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** An ordinary app with a sign-in form, for testing what the vault calls a login saved from an app. */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String page = getIntent().getStringExtra("page");
        if (page != null) {
            WebView web = new WebView(this);
            web.setWebViewClient(new WebViewClient());
            // Android 15 and newer draw the page behind the title bar, which hid the first field.
            LinearLayout frame = new LinearLayout(this);
            frame.setPadding(0, 300, 0, 0);
            frame.addView(web, new LinearLayout.LayoutParams(-1, -1));
            setContentView(frame);
            web.loadUrl(page);
            return;
        }
        EditText user = new EditText(this);
        user.setHint("Shop user");
        user.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
        EditText password = new EditText(this);
        password.setHint("Shop password");
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);
        Button button = new Button(this);
        button.setText("Sign in now");
        button.setOnClickListener(v -> {
            getSystemService(AutofillManager.class).commit();
            TextView done = new TextView(this);
            done.setText("You are signed in");
            setContentView(done);
        });
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(60, 300, 60, 60);
        form.addView(user);
        form.addView(password);
        form.addView(button);
        if (Build.VERSION.SDK_INT >= 34) {
            Button system = new Button(this);
            system.setText("Save with Android");
            system.setOnClickListener(v -> saveWithAndroid(user.getText().toString(), password.getText().toString()));
            form.addView(system);
        }
        String name = getIntent().getStringExtra("user");
        if (name != null) {
            form.removeAllViews();
            form.addView(passkeyButton("Make passkey", v -> makePasskey(name)));
            form.addView(passkeyButton("Use passkey", v -> usePasskey(getIntent().getStringExtra("allow"))));
        }
        setContentView(form);
    }

    private static final String KEY = "androidx.credentials.BUNDLE_KEY_";
    private static final String TYPE = "androidx.credentials.TYPE_PUBLIC_KEY_CREDENTIAL";
    private static final String CHALLENGE = "dGVzdC1jaGFsbGVuZ2UtdGVzdC1jaGFsbGVuZ2U";

    private Button passkeyButton(String text, View.OnClickListener action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setOnClickListener(action);
        return button;
    }

    private static Bundle passkeyData(String subtype, String json) {
        Bundle data = new Bundle();
        data.putString(KEY + "SUBTYPE", "androidx.credentials.BUNDLE_VALUE_SUBTYPE_" + subtype);
        data.putString(KEY + "REQUEST_JSON", json);
        return data;
    }

    /** Logs a long text in pieces, because a log line has a size limit. */
    private static void log(String kind, String text) {
        for (int i = 0; i * 1000 < text.length(); i++) {
            Log.i("PASSKEY", kind + " " + i + " " + text.substring(i * 1000, Math.min(text.length(), (i + 1) * 1000)));
        }
        Log.i("PASSKEY", kind + " END");
    }

    private void makePasskey(String user) {
        String id = Base64.encodeToString(user.getBytes(), Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        String json = "{\"challenge\":\"" + CHALLENGE + "\",\"rp\":{\"name\":\"Edge Test Shop\",\"id\":\"example.com\"},"
                + "\"user\":{\"id\":\"" + id + "\",\"name\":\"" + user + "\",\"displayName\":\"" + user + "\"},"
                + "\"pubKeyCredParams\":[{\"type\":\"public-key\",\"alg\":-7}],\"timeout\":120000,\"attestation\":\"none\","
                + "\"excludeCredentials\":[],\"authenticatorSelection\":{\"residentKey\":\"required\","
                + "\"requireResidentKey\":true,\"userVerification\":\"discouraged\"}}";
        Bundle data = passkeyData("CREATE_PUBLIC_KEY_CREDENTIAL_REQUEST", json);
        Bundle display = new Bundle();
        display.putCharSequence(KEY + "USER_ID", user);
        Bundle query = new Bundle(data);
        data.putBundle(KEY + "REQUEST_DISPLAY_INFO", display);
        getSystemService(CredentialManager.class).createCredential(this,
                new CreateCredentialRequest.Builder(TYPE, data, query).setAlwaysSendAppInfoToProvider(true).build(),
                null, getMainExecutor(), new OutcomeReceiver<CreateCredentialResponse, CreateCredentialException>() {
                    @Override
                    public void onResult(CreateCredentialResponse response) {
                        log("MAKE", response.getData().getString(KEY + "REGISTRATION_RESPONSE_JSON"));
                    }

                    @Override
                    public void onError(CreateCredentialException e) {
                        Log.i("PASSKEY", "MAKE ERROR " + e.getType() + " " + e.getMessage());
                    }
                });
    }

    private void usePasskey(String allow) {
        String json = "{\"challenge\":\"" + CHALLENGE + "\",\"rpId\":\"example.com\",\"timeout\":120000,"
                + "\"userVerification\":\"discouraged\",\"allowCredentials\":[{\"type\":\"public-key\",\"id\":\"" + allow + "\"}]}";
        Bundle data = passkeyData("GET_PUBLIC_KEY_CREDENTIAL_OPTION", json);
        GetCredentialRequest request = new GetCredentialRequest.Builder(new Bundle())
                .addCredentialOption(new CredentialOption.Builder(TYPE, data, new Bundle(data)).build())
                .build();
        getSystemService(CredentialManager.class).getCredential(this, request, null, getMainExecutor(),
                new OutcomeReceiver<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        log("USE", response.getCredential().getData().getString(KEY + "AUTHENTICATION_RESPONSE_JSON"));
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        Log.i("PASSKEY", "USE ERROR " + e.getType() + " " + e.getMessage());
                    }
                });
    }

    /** Asks Android's password prompt to save the login. The names are those of androidx.credentials. */
    private void saveWithAndroid(String user, String password) {
        String prefix = "androidx.credentials.BUNDLE_KEY_";
        Bundle display = new Bundle();
        display.putCharSequence(prefix + "USER_ID", user);
        Bundle data = new Bundle();
        data.putString(prefix + "ID", user);
        data.putString(prefix + "PASSWORD", password);
        data.putBundle(prefix + "REQUEST_DISPLAY_INFO", display);
        CreateCredentialRequest request = new CreateCredentialRequest.Builder(
                "android.credentials.TYPE_PASSWORD_CREDENTIAL", data, new Bundle())
                .setAlwaysSendAppInfoToProvider(true)
                .build();
        getSystemService(CredentialManager.class).createCredential(this, request, null, getMainExecutor(),
                new OutcomeReceiver<CreateCredentialResponse, CreateCredentialException>() {
                    @Override
                    public void onResult(CreateCredentialResponse response) {
                        setTitle("Saved");
                    }

                    @Override
                    public void onError(CreateCredentialException e) {
                        setTitle("Failed: " + e.getType());
                    }
                });
    }
}
