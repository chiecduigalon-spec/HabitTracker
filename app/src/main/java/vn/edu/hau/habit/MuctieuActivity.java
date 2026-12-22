package vn.edu.hau.habit;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class MuctieuActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.muctieu);

        NavHelper.bind(this, R.id.btnContinue, DangnhapActivity.class, false);
        NavHelper.bind(this, R.id.btnSkip, DangnhapActivity.class, false);

    }
}