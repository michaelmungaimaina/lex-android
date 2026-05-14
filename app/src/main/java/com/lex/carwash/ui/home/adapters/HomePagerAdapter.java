package com.lex.carwash.ui.home.adapters;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import com.lex.carwash.ui.home.fragments.*;

public class HomePagerAdapter extends FragmentStateAdapter {

    public static final int TAB_POS = 0;
    public static final int TAB_UNMATCHED = 1;
    public static final int TAB_CASH = 2;
    public static final int TAB_COMMISSIONS = 3;
    private static final int TAB_COUNT = 4;

    public HomePagerAdapter(@NonNull FragmentActivity fa) { super(fa); }

    @NonNull @Override
    public Fragment createFragment(int position) {
        switch (position) {
            case TAB_POS:          return PosFragment.newInstance();
            case TAB_UNMATCHED:    return UnmatchedFragment.newInstance();
            case TAB_CASH:         return CashFragment.newInstance();
            case TAB_COMMISSIONS:  return CommissionsFragment.newInstance();
            default: return PosFragment.newInstance();
        }
    }

    @Override public int getItemCount() { return TAB_COUNT; }
}
