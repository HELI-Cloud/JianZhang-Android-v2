package com.jianzhang.app;

import com.jianzhang.core.data.LedgerRepository;
import com.jianzhang.core.database.AppDatabase;

final class InMemoryLedger {
    static LedgerRepository create(AppDatabase db) { return new LedgerRepository(db); }
}
