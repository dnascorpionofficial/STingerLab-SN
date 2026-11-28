package scorpion.stingerlab.sn;

import scorpion.stingerlab.sn.IFileChangeListener;

interface IFileWatcher {
    void start(String root, IFileChangeListener listener);
    void stop(IFileChangeListener listener);
}
