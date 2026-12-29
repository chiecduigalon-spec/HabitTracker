package vn.edu.hau.habit;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

public class GioithieuActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.gioithieu);

        NavHelper.bind(this, R.id.imageView2, NhipdoActivity.class, false);
    }
}
