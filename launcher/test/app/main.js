// Behaves like the launcher of Minecraft, whose pages also come from Chromium. FAKE_MODE chooses what happens: see run.ps1
const { app, BrowserWindow, ipcMain } = require('electron');
const { spawn } = require('child_process');
const fs = require('fs'), path = require('path');
const mode = process.env.FAKE_MODE, note = text => fs.appendFileSync(process.env.FAKE_LOG, text + '\n');

app.disableHardwareAcceleration();
app.whenReady().then(() => {
    const window = new BrowserWindow({ width: 1000, height: 640, x: 10, y: 10, title: 'Minecraft Launcher', backgroundColor: '#ff00ff', webPreferences: { nodeIntegration: true, contextIsolation: false } });
    window.setMenu(null);
    const list = JSON.parse(fs.readFileSync(path.join(process.env.APPDATA, '.minecraft', 'launcher_profiles.json'))).profiles;
    const first = Object.values(list).sort((a, b) => b.lastUsed.localeCompare(a.lastUsed))[0];
    note('first ' + first.lastVersionId);
    const chosen = mode === 'other' ? { name: 'Fabric 1.20', lastVersionId: 'fabric-1.20' } : first;
    setTimeout(() => window.loadFile('index.html', { query: { mode, name: chosen.name, version: chosen.lastVersionId } }), 1500);
    ipcMain.on('click', (_, name) => {
        note('click ' + name);
        if (name !== 'JOUER' || mode === 'warning') return;
        setTimeout(() => {
            const game = spawn(process.env.FAKE_GAME, [], { detached: true, stdio: 'ignore' });
            if (mode !== 'keep') window.hide();
            game.on('exit', () => { if (!window.isDestroyed()) window.show(); });
        }, 1500);
    });
});
app.on('window-all-closed', () => { note('closed'); app.quit(); });
