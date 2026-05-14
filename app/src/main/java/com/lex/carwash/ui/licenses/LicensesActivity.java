package com.lex.carwash.ui.licenses;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.lex.carwash.R;

public class LicensesActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_licenses);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvLicenses)).setText(buildLicenseText());
    }

    private String buildLicenseText() {
        return "LEX CARWASH & CARPET CLEANERS — OPEN SOURCE LICENCES\n" +
               "═══════════════════════════════════════════════════════\n\n" +

               "── APP LICENCE ─────────────────────────────────────────\n" +
               "Lex Carwash POS v2.0\n" +
               "Copyright © 2025 Lex Carwash & Carpet Cleaners.\n" +
               "All rights reserved. Proprietary software.\n\n" +

               "── THIRD-PARTY LIBRARIES ───────────────────────────────\n\n" +

               "Retrofit 2.9.0\n" +
               "Copyright © 2013 Square, Inc.\n" +
               "Licensed under Apache License 2.0\n" +
               "https://square.github.io/retrofit/\n\n" +

               "OkHttp 4.10.0\n" +
               "Copyright © 2019 Square, Inc.\n" +
               "Licensed under Apache License 2.0\n" +
               "https://square.github.io/okhttp/\n\n" +

               "Gson 2.10.1\n" +
               "Copyright © 2008 Google Inc.\n" +
               "Licensed under Apache License 2.0\n" +
               "https://github.com/google/gson\n\n" +

               "Room Database (AndroidX) 2.6.0\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n" +
               "https://developer.android.com/jetpack/androidx/releases/room\n\n" +

               "Material Components for Android 1.11.0\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n" +
               "https://material.io/develop/android\n\n" +

               "RecyclerView (AndroidX) 1.3.2\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n" +
               "https://developer.android.com/jetpack/androidx/releases/recyclerview\n\n" +

               "ViewPager2 (AndroidX) 1.1.0\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n" +
               "https://developer.android.com/jetpack/androidx/releases/viewpager2\n\n" +

               "SwipeRefreshLayout (AndroidX) 1.2.0\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n" +
               "https://developer.android.com/jetpack/androidx/releases/swiperefreshlayout\n\n" +

               "CardView (AndroidX) 1.0.0\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n\n" +

               "ConstraintLayout (AndroidX) 2.1.4\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n\n" +

               "DrawerLayout (AndroidX) 1.2.0\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n\n" +

               "Lifecycle (AndroidX) 2.7.0\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n\n" +

               "Fragment (AndroidX) 1.6.2\n" +
               "Copyright © The Android Open Source Project\n" +
               "Licensed under Apache License 2.0\n\n" +

               "── BACKEND LIBRARIES ───────────────────────────────────\n\n" +

               "Express.js 4.18.2\n" +
               "Copyright © 2010 TJ Holowaychuk\n" +
               "Licensed under MIT License\n" +
               "https://expressjs.com/\n\n" +

               "Sequelize 6.35.2\n" +
               "Copyright © 2010-2023 Sequelize contributors\n" +
               "Licensed under MIT License\n" +
               "https://sequelize.org/\n\n" +

               "JSON Web Token (jsonwebtoken) 9.0.2\n" +
               "Copyright © 2015 Auth0, Inc.\n" +
               "Licensed under MIT License\n\n" +

               "bcryptjs 2.4.3\n" +
               "Copyright © 2012 Tobias Schneider\n" +
               "Licensed under BSD-3-Clause\n\n" +

               "Axios 1.6.0\n" +
               "Copyright © 2014-present Matt Zabriskie\n" +
               "Licensed under MIT License\n\n" +

               "Winston 3.11.0\n" +
               "Copyright © 2010 Charlie Robbins\n" +
               "Licensed under MIT License\n\n" +

               "Multer 1.4.5-lts.1\n" +
               "Copyright © 2014 Hage Yaapa\n" +
               "Licensed under MIT License\n\n" +

               "Helmet 7.1.0\n" +
               "Copyright © 2012-2024 Evan Hahn, Adam Baldwin\n" +
               "Licensed under MIT License\n\n" +

               "CORS 2.8.5\n" +
               "Copyright © 2013 Troy Goode\n" +
               "Licensed under MIT License\n\n" +

               "── APACHE LICENCE 2.0 ──────────────────────────────────\n" +
               "Licensed under the Apache License, Version 2.0 (the \"License\");\n" +
               "you may not use this file except in compliance with the License.\n" +
               "A copy of the License is available at:\n" +
               "http://www.apache.org/licenses/LICENSE-2.0\n\n" +

               "── MIT LICENCE ─────────────────────────────────────────\n" +
               "Permission is hereby granted, free of charge, to any person\n" +
               "obtaining a copy of this software and associated documentation\n" +
               "files (the \"Software\"), to deal in the Software without\n" +
               "restriction, including without limitation the rights to use,\n" +
               "copy, modify, merge, publish, distribute, sublicense, and/or\n" +
               "sell copies of the Software, and to permit persons to whom the\n" +
               "Software is furnished to do so, subject to the following\n" +
               "conditions: The above copyright notice and this permission\n" +
               "notice shall be included in all copies or substantial portions\n" +
               "of the Software.\n";
    }
}
