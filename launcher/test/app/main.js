// Behaves like the launcher of Minecraft: its page also comes from Chromium, and does not describe itself. FAKE_MODE chooses what happens: see run.ps1
const { app, BrowserWindow, ipcMain } = require('electron');
const { spawn } = require('child_process');
const fs = require('fs'), path = require('path');
const mode = process.env.FAKE_MODE, note = text => fs.appendFileSync(process.env.FAKE_LOG, text + '\n');

app.disableHardwareAcceleration();
app.commandLine.appendSwitch('disable-renderer-accessibility');
if (mode === 'large') app.commandLine.appendSwitch('force-device-scale-factor', '1.5');
app.whenReady().then(() => {
    const size = mode === 'large' ? { width: 680, height: 460 } : { width: mode === 'wide' ? 2560 : 1010, height: 690 };
    const window = new BrowserWindow({ ...size, enableLargerThanScreen: true, x: 0, y: 0, title: 'Minecraft Launcher', backgroundColor: '#ff00ff', webPreferences: { nodeIntegration: true, contextIsolation: false } });
    window.setMenu(null);
    const list = JSON.parse(fs.readFileSync(path.join(process.env.APPDATA, '.minecraft', 'launcher_profiles.json'))).profiles;
    const sorted = Object.values(list).sort((a, b) => b.lastUsed.localeCompare(a.lastUsed));
    note('first ' + sorted[0].lastVersionId);
    const chosen = mode === 'other' ? sorted[1] : sorted[0];
    ipcMain.handle('page', () => ({ mode, name: chosen.name, version: chosen.lastVersionId, icon: chosen.icon }));
    setTimeout(() => window.loadFile('index.html'), 1500);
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
