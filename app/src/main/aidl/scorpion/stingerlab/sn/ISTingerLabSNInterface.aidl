package scorpion.stingerlab.sn;

import android.content.pm.PackageInfo;
import rikka.parcelablelist.ParcelableListSlice;

interface ISTingerLabSNInterface {
    ParcelableListSlice<PackageInfo> getPackages(int flags);
}
