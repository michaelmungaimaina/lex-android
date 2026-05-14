package com.lex.carwash.data.network;

import com.lex.carwash.BuildConfig;
import com.lex.carwash.data.prefs.SessionManager;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import java.util.concurrent.TimeUnit;

public class ApiClient {
    private static Retrofit retrofit;
    private static String currentToken;

    public static ApiService getService(SessionManager session) {
        String token = session != null ? session.getToken() : null;
        if (retrofit == null || !tokenMatches(token)) {
            rebuild(token);
        }
        return retrofit.create(ApiService.class);
    }

    private static boolean tokenMatches(String token) {
        if (currentToken == null && token == null) return true;
        if (currentToken == null || token == null) return false;
        return currentToken.equals(token);
    }

    private static void rebuild(String token) {
        currentToken = token;
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(BuildConfig.DEBUG ? HttpLoggingInterceptor.Level.BODY
                                           : HttpLoggingInterceptor.Level.NONE);

        OkHttpClient.Builder httpBuilder = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .addInterceptor(chain -> {
                    Request.Builder builder = chain.request().newBuilder()
                            .addHeader("Accept", "application/json")
                            .addHeader("Content-Type", "application/json");
                    if (token != null && !token.isEmpty()) {
                        builder.addHeader("Authorization", "Bearer " + token);
                    }
                    return chain.proceed(builder.build());
                });

        retrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .client(httpBuilder.build())
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    public static void reset() { retrofit = null; currentToken = null; }
}
