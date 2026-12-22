package com.edgeitky.testshop;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.autofill.AutofillManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

/** An ordinary app with a sign-in form, for testing what the vault calls a login saved from an app. */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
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
            finish();
        });
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(60, 300, 60, 60);
        form.addView(user);
        form.addView(password);
        form.addView(button);
        setContentView(form);
    }
}
