package com.anzuku.toolkit.core.shell;

import android.os.Bundle;

interface IShellService {
    void destroy() = 16777114;
    Bundle exec(String command, long timeoutMs) = 1;
    int getUid() = 2;
}
