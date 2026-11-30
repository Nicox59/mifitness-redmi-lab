package cl.niar.esferasredmi;

interface ICompanionPause {
    void pause(in IBinder client, int miFitness, int notifyApp) = 0;
    void recover(int miFitness, int notifyApp) = 1;
    void destroy() = 16777114;
}
