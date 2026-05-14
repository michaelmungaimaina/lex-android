package com.lex.carwash.data.prefs;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {

    private static final String PREFS   = "lex_session";
    private static final String KEY_TOKEN    = "jwt_token";
    private static final String KEY_REFRESH  = "refresh_token";
    private static final String KEY_USER_ID  = "user_id";
    private static final String KEY_NAME     = "user_name";
    private static final String KEY_ROLE     = "user_role";
    private static final String KEY_BRANCH   = "branch_id";
    private static final String KEY_BRANCH_NAME= "branch_name";
    private static final String KEY_LAST_SYNC= "last_sync";

    private final SharedPreferences prefs;

    public SessionManager(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void saveSession(String token, String refreshToken, int userId,
                            String name, String role, int branchId) {
        saveSession(token, refreshToken, userId, name, role, branchId, "Branch " + branchId);
    }
    public void saveSession(String token, String refreshToken, int userId,
                            String name, String role, int branchId, String branchName) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_REFRESH, refreshToken)
            .putInt(KEY_USER_ID, userId)
            .putString(KEY_NAME, name)
            .putString(KEY_ROLE, role)
            .putInt(KEY_BRANCH, branchId)
            .putString(KEY_BRANCH_NAME, branchName)
            .apply();
    }

    public void clearSession() {
        prefs.edit().clear().apply();
    }

    public boolean isLoggedIn()       { return getToken() != null && !getToken().isEmpty(); }
    public String  getToken()         { return prefs.getString(KEY_TOKEN, ""); }
    public String  getRefreshToken()  { return prefs.getString(KEY_REFRESH, ""); }
    public int     getUserId()        { return prefs.getInt(KEY_USER_ID, 0); }
    public String  getUserName()      { return prefs.getString(KEY_NAME, "User"); }
    public String  getRole()          { return prefs.getString(KEY_ROLE, "ATTENDANT"); }
    public int     getBranchId()      { return prefs.getInt(KEY_BRANCH, 1); }
    public String  getBranchName()    { return prefs.getString(KEY_BRANCH_NAME, "Branch " + getBranchId()); }
    public void    setBranchName(String n){ prefs.edit().putString(KEY_BRANCH_NAME, n).apply(); }
    public long    getLastSync()      { return prefs.getLong(KEY_LAST_SYNC, 0); }
    public void    setLastSync(long t){ prefs.edit().putLong(KEY_LAST_SYNC, t).apply(); }
    // String timestamp versions for sync
    public String  getLastSyncTimestamp() { return prefs.getString("last_sync_ts", null); }
    public void    setLastSyncTimestamp(String ts) { prefs.edit().putString("last_sync_ts", ts).apply(); }
    public void    setToken(String t) { prefs.edit().putString(KEY_TOKEN, t).apply(); }

    // Role checks
    public boolean isDirector()       { return "DIRECTOR".equals(getRole()); }
    public boolean isOpsManager()     { return "OPS_MANAGER".equals(getRole()); }
    public boolean isSupervisor()     { return "SUPERVISOR".equals(getRole()); }
    public boolean isPayrollAdmin()   { return "PAYROLL_ADMIN".equals(getRole()); }
    public boolean isAttendant()      { return "ATTENDANT".equals(getRole()); }
    public boolean canAuthorizeDiscount() {
        String r = getRole();
        return "DIRECTOR".equals(r) || "OPS_MANAGER".equals(r);
    }
    public boolean canManageUsers() {
        String r = getRole();
        return "DIRECTOR".equals(r) || "OPS_MANAGER".equals(r);
    }
    public boolean canViewAllBranches() {
        String r = getRole();
        return "DIRECTOR".equals(r) || "OPS_MANAGER".equals(r) || "PAYROLL_ADMIN".equals(r);
    }
    public int getRoleLevel() {
        switch (getRole()) {
            case "DIRECTOR":     return 5;
            case "OPS_MANAGER":  return 4;
            case "PAYROLL_ADMIN":return 3;
            case "SUPERVISOR":   return 2;
            default:             return 1;
        }
    }
}
