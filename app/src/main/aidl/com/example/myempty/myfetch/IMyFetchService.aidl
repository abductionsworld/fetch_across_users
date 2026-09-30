package com.example.myempty.myfetch;

interface IMyFetchService {
    String executeCommand(String command);
    String getInstalledAppsWithLabels(int userId, boolean systemApps);
    String getSingleAppIconBase64(String apkPath, int iconResId);
    
    // ADDED: Takes your array list of checked packages and installs them row by row
    boolean installPackagesToUser(in List<String> packageNames, int targetUserId);
    boolean installExisting(
    String packageName,
    int targetUserId
);
}
