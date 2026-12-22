package vn.edu.hau.habit;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class SansangActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.sansang);

        NavHelper.bind(this, R.id.btnContinue, NhipdoActivity.class, false);
        NavHelper.bind(this, R.id.btnSkip, DangnhapActivity.class, false);
    }
}