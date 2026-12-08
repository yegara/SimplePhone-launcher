package com.simplephone.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Opens when another app or a link asks to dial a number. Big number + big CALL button. */
public class DialActivity extends Activity {
    private EditText numberField;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int m = Ui.dp(this, 10);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(m, m * 3, m, m);
        root.setFitsSystemWindows(true);

        String number = "";
        if (getIntent() != null && getIntent().getData() != null) {
            number = getIntent().getData().getSchemeSpecificPart();
        }
        numberField = new EditText(this);
        numberField.setText(number);
        numberField.setInputType(InputType.TYPE_CLASS_PHONE);
        numberField.setTextColor(Ui.WHITE);
        numberField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        numberField.setGravity(Gravity.CENTER);
        numberField.setHint("Number");
        root.addView(numberField, Ui.wrap());

        TextView call = Ui.bigButton(this, "📞  CALL", Ui.GREEN, Ui.WHITE);
        Ui.onClick(call, v -> {
            if (CallHelper.call(this, numberField.getText().toString())) finish();
        });
        TextView cancel = Ui.bigButton(this, "CANCEL", Ui.GREY, Ui.WHITE);
        Ui.onClick(cancel, v -> finish());
        root.addView(call, Ui.weight(true, 2f, m));
        root.addView(cancel, Ui.weight(true, 1f, m));
        setContentView(root);
    }
}
