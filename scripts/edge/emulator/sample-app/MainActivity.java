package com.edgeitky.testshop;

import android.app.Activity;
import android.credentials.CreateCredentialException;
import android.credentials.CreateCredentialRequest;
import android.credentials.CreateCredentialResponse;
import android.credentials.CredentialManager;
import android.os.Build;
import android.os.Bundle;
import android.os.OutcomeReceiver;
import android.text.InputType;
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
            setContentView(web);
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
        setContentView(form);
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
