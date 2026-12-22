package com.maxr3.taskmanager;

interface IShizukuTaskService {
    void destroy() = 16777114;
    String readProcMemInfo() = 1;
    String readProcStat() = 2;
    String dumpProcesses() = 3;
    String dumpMemInfoSummary() = 4;
    String dumpProcessMemInfo(String packageName) = 5;
    int forceStopPackage(String packageName) = 6;
    int killPid(int pid) = 7;
}
