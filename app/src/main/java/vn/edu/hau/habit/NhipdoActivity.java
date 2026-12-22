package vn.edu.hau.habit;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class NhipdoActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.nhipdo);

        NavHelper.bind(this, R.id.btnContinue, MuctieuActivity.class, false);
        NavHelper.bind(this, R.id.btnSkip, DangnhapActivity.class, false);
    }
}