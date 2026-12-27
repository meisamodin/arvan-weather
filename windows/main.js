// Arvan Weather for Windows: a small window around the same web app, nothing else.
const { app, BrowserWindow, shell, Menu } = require('electron');
const path = require('path');
if (!app.requestSingleInstanceLock()) app.quit();
function open() {
  const w = new BrowserWindow({
    width: 460, height: 900, minWidth: 360, minHeight: 560, backgroundColor: '#0b1326',
    title: 'هواشناسی آروان', icon: path.join(__dirname, 'www', 'icons', 'icon-512.png'), autoHideMenuBar: true,
    webPreferences: { contextIsolation: true, sandbox: true }
  });
  Menu.setApplicationMenu(null);
  w.loadFile(path.join(__dirname, 'www', 'index.html'));
  // outside links open in the normal browser
  w.webContents.setWindowOpenHandler(({ url }) => { if (/^https?:/.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  app.on('second-instance', () => { if (w.isMinimized()) w.restore(); w.focus(); });
}
app.whenReady().then(open);
app.on('window-all-closed', () => app.quit());
