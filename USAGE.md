# 📖 pynb User Guide & Usage Techniques

Welcome to **pynb**! This guide covers how to open and read Jupyter notebooks, create and edit cells, run Python on your phone (Termux) or on your own server (SSH), use code suggestions, and save your work back to `.ipynb`.

---

## 🚀 How to Start the App

1. Locate the **pynb** icon on your Android home screen or app drawer.
2. Tap the icon to launch the app.
3. The home screen shows your recent notebooks and folders, the built-in samples, and buttons to open a folder or a single notebook.

---

## 📂 Opening Notebooks

There are several ways to open and read Jupyter notebooks in **pynb**:

### 1. Folder Workspace Explorer
  - Tap **"Choose Folder Workspace"** on the home screen.
  - The Android system directory selector appears. Navigate to any folder containing your Python scripts or Jupyter notebooks (e.g. `Downloads`, `Documents/PythonProjects`, an SD card, or Google Drive folder).
  - Tap **"Use this folder"** and grant read permission.
  - You can now traverse subfolders, jump across breadcrumb ancestors, filter by `.ipynb Only`, or search files in real time.
  - Tap any `.ipynb` file to open it in the reader.

### 2. Single Notebook File Picker
  - Tap **"Open Single Notebook (.ipynb)"** on the home screen.
  - Select any `.ipynb` or `.json` file from your device storage or cloud provider.

### 3. External File Managers & Browsers
  - Whenever you tap an `.ipynb` file in WhatsApp, Telegram, Gmail, Chrome, or any Android file manager, select **pynb** from the "Open with" app chooser to inspect the notebook immediately.

### 4. Built-In Sample Notebooks
  - From the main screen, tap any of the three preloaded sample notebooks:
    - **Data Science & Matplotlib**: Pandas DataFrames, summary statistics, and convergence plots.
    - **Machine Learning & Diagnostics**: Classifier evaluation metrics and error traceback examples.
    - **Python Fundamentals & Syntax**: OOP classes, lambdas, and stdout outputs.

### 5. Create a New Notebook
  - Tap **"New Notebook"** on the home screen, or **+** in the folder browser's toolbar.
  - Choose a folder and a name (keep the `.ipynb` ending). A blank notebook is created and opened, ready for its first cell.

---

## 📓 Inside the Notebook Viewer

- **Smooth Scrolling**: Scroll naturally through hundreds of cells at 60/120 FPS.
- **Copy Code / Markdown**: Tap the copy icon on any code or markdown cell header to copy its contents to the clipboard.
- **Source / Rendered Toggle**: Tap the "Source" button on any Markdown cell to inspect the raw markdown syntax.
- **Outputs**: Text, pictures, SVG, LaTeX, Markdown and static HTML are shown. Scripts don't run, so interactive charts (Plotly, Bokeh, widgets) show a hint instead.
- **Pasted Pictures**: Pictures pasted into Markdown cells in Jupyter are shown. Pictures stored as separate files next to the notebook are not; their names are listed below the cell.
- **Web Pictures**: Pictures that a Markdown cell links to on the web are not loaded until you tap **Load pictures from the web…** and confirm. Only `https` pictures can be loaded.
- **Collapse / Expand**: Tap the collapse arrow on long code blocks to fold or unfold the cell.
- **Inspect Plots**: Tap any Matplotlib or Seaborn figure to open it in fullscreen mode with pinch-to-zoom and pan.
- **Table of Contents (Outline)**: Tap the Outline icon in the top toolbar to view all Markdown headings and jump straight to any section.
- **Search in Notebook**: Tap the magnifying glass icon in the top toolbar to search across cell code and text. Use the arrows to cycle between matches.
- **Font Size Scaling**: Use `A+` or `A-` from the top menu to adjust text sizing for comfortable reading.
- **Line Numbers**: Toggle line numbers on/off from the options menu.

---

## 🧮 Math & Diagrams in Markdown

- **LaTeX math**: inline `$E = mc^2$`, and display equations with `$$...$$`, `\[...\]` or `\begin{align}...\end{align}`. Wide equations shrink to fit the screen.
- **Mermaid diagrams**: a fenced block marked `mermaid` is drawn as a diagram (flowchart, sequence, class, state, Gantt, pie…):

  ````markdown
  ```mermaid
  graph TD
    A[Load data] --> B{Clean?}
    B -- yes --> C[Train model]
    B -- no --> A
  ```
  ````

  Diagrams are drawn offline with a bundled copy of Mermaid and follow the light / dark theme. A diagram with a syntax error shows the error message instead. Tap a diagram to open it in the zoomable viewer.

---

## ✏️ Editing Cells

Tap ✏️ on a markdown or code cell to open the full-screen editor.

- **Code cells**: Python syntax highlighting, automatic indentation (a new line keeps the previous line's indentation and adds a level after a `:`), and a key bar with **⇥** (indent; indents every selected line), **⇤** (unindent) and symbols that are awkward on phone keyboards.
- **Auto-closing**: typing `(`, `[`, `{`, `"` or `'` in a code cell adds the closing one after the cursor. Type the closing one to skip over it, or delete the opening one of an empty pair to remove both.
- **Markdown cells**: a key bar with `#`, `*`, `` ` ``, `$`, `>`, `|` and brackets.
- **✓ Done** applies the edit; **▶ Apply and run** also runs a code cell (see below). Closing with ✕ or Back asks before discarding changes.

Edited cells keep their outputs until they are run again. Use **Save** to write the changes into the `.ipynb` file.

### ➕ Adding & Deleting Cells

Tap **+** on any cell to add a code or markdown cell above or below it, or use the **Code** / **Markdown** buttons at the end of the notebook. The editor opens for the new cell; **✓ Done** or **▶ Apply and run** adds it, and closing with ✕ or Back adds nothing.

Tap the trash icon on a cell to delete it. **Undo** appears at the bottom for a few seconds and puts the cell back with its outputs. A running or queued cell cannot be deleted until it finishes. The file itself only changes when you **Save**.

### 💡 Code Suggestions & Parameter Hints

When a kernel is connected (Termux or SSH server), typing in a code cell's editor shows suggestions in a strip above the key bar. Tap one to insert it. They come from the running Python session: variables defined by earlier cells and their attributes (`df.` → `head`, `describe`…), functions, keywords, builtins, and installed modules after `import` / `from … import`. Inside a call, a bar shows the function's parameters with the one you are typing highlighted. For example, typing `range(1, ` shows `range(start, stop[, step])` with `stop` highlighted. The bar goes away when you type `)`. Suggestions and hints only appear while connected. A kernel started by an older pynb version has no suggestions until you choose **Stop Python Kernel** and connect again.

---

## ▶️ Running Cells with Termux

pynb can run code cells with the Python interpreter of a virtual environment (`.venv`) in [Termux](https://termux.dev). Variables persist between cells, like in Jupyter.

### One-time setup (in Termux)

1. Allow other apps to start commands in Termux:
   ```sh
   echo "allow-external-apps=true" >> ~/.termux/termux.properties
   termux-reload-settings
   ```
2. Create a virtual environment if you do not have one:
   ```sh
   pkg install python
   python -m venv ~/myproject/.venv
   ```
   For numpy / matplotlib, install them with `pkg install python-numpy matplotlib` and create the venv with `--system-site-packages`.

### Connecting

1. Open a notebook and tap ▶ on a code cell (or choose **Connect to Python…** from the menu), and pick **Termux**.
2. Enter the `.venv` path, e.g. `~/myproject/.venv`. The working directory defaults to the folder that contains the `.venv`.
3. Allow the **Run commands in Termux environment** permission when Android asks.

pynb starts `<venv>/bin/python` in Termux's background and talks to it over `127.0.0.1` with a random per-session token. The toolbar shows the Python version and whether the kernel is idle or busy.

---

## 🌐 Running Cells on an SSH Server (AWS EC2, VPS…)

Cells can also run on a Linux or macOS server you can reach over SSH, with the Python of a `.venv` on that server.

### One-time setup (on the server)

```bash
python3 -m venv ~/myproject/.venv
~/myproject/.venv/bin/pip install numpy pandas matplotlib   # whatever your notebooks need
```

For AWS EC2, the security group only needs inbound **SSH (port 22)**. The kernel is never exposed to the internet.

### Connecting

1. Choose **Connect to Python…** and pick **SSH server**.
2. Enter the host (e.g. `ec2-1-2-3-4.compute.amazonaws.com`), port and user. On EC2 the user is usually `ec2-user` (Amazon Linux), `ubuntu` (Ubuntu) or `admin` (Debian).
3. Choose **Private key** and select your key file (the EC2 `.pem`, `id_ed25519`, `id_rsa`…; add its passphrase if it has one), or choose **Password**.
4. Enter the `.venv` path on the server, e.g. `~/myproject/.venv`.
5. The first time, pynb shows the server's host-key fingerprint. Compare it with the server's own (`ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub`) and tap **Trust and connect**. If the key changes later, pynb warns you before connecting.

pynb copies its small kernel script to `~/.pynb/` on the server, starts it with `<venv>/bin/python` listening only on the server's `127.0.0.1`, and reaches it through an SSH port forward. Servers are saved for next time; keys and passwords are encrypted with the Android Keystore. **Forget this server** removes a server and its credentials.

Good to know:

- Code, files, `!shell`, `%pip` and `%cd` act on the **server**. The notebook itself is still saved on your phone.
- The server kernel keeps running if the connection drops or the app is closed (it stops by itself after 4 hours idle). pynb reconnects to it automatically, so your variables are kept: if the connection dropped while idle, just tap ▶ and the cell runs after reconnecting. If it can't, tap **Connect** once the server is reachable again: with the same `.venv` and working directory you get the same kernel back. For fresh variables, use **Restart Kernel**. If the connection drops *while* a cell runs, that cell's output is lost, and pynb does not run it again by itself, because it may still be running on the server.
- The server needs `sh` and must allow SSH port forwarding (`AllowTcpForwarding`, on by default). Windows servers, PuTTY `.ppk` keys (convert them with `puttygen key.ppk -O private-openssh -o key.pem`) and two-factor prompts are not supported.

---

## 💾 Running and Saving

- **▶ / ■** on a cell runs it or stops it. **Run All** runs every code cell and stops at the first error.
- **Interrupt**, **Restart** (fresh variables) and **Stop Python Kernel** are in the menu.
- **Stop Python Kernel** is also the ■ button on the home screen. It ends the Python process, including any pynb kernel left behind in Termux, so you never have to find and kill it there. Closing the app does not stop the kernel: it keeps your variables and ends by itself after 4 hours idle.
- **Save** writes your edits and outputs into the `.ipynb` file. Only changed cells are rewritten, and the file keeps Jupyter's own formatting. Notebooks that cannot be overwritten (samples, read-only files) are saved with **Save As…**.

**Supported:** printed output, the value of the last line, `display()`, rich `_repr_*_` objects, matplotlib figures, tracebacks, `!shell commands`, `%pip`, `%cd`, `%pwd`, `%time`, `%%bash` and `%%writefile`. Outputs appear when a cell finishes (they are not streamed live), and `input()` is not supported.

### Unsaved changes

pynb keeps a draft of unsaved changes and outputs in its private storage, so they are not lost if Android ends the app. Text in an open cell editor also comes back when Android restores the app, but not if you swipe the app away. Opening the notebook again restores your changes, still marked **● unsaved**; the `.ipynb` file only changes when you **Save**. Saving, or leaving with **Discard**, deletes the draft. If the file was changed by another app in the meantime, pynb asks which version to use. Drafts are not part of Android backups and are deleted after 30 days without changes. Notebooks in the old nbformat 3 can't be saved by pynb, so they get no drafts either.

---

## 🛟 Troubleshooting

- **"Could not reach Termux" / the kernel does not start**: open the Termux app once, check that `allow-external-apps=true` is in `~/.termux/termux.properties` (then run `termux-reload-settings`), and that the `.venv` path is right.
- **SSH: "Could not reach host"**: check the address and your network, and that the firewall (for AWS: the security group) allows inbound SSH on the port you entered.
- **SSH: "Authentication failed"**: check the user name (EC2: `ec2-user`, `ubuntu`, `admin`…) and that your key is in the server's `~/.ssh/authorized_keys`.
- **SSH: "No Python at …/bin/python"**: the `.venv` path does not exist on the server; create it with `python3 -m venv <path>`.
- **"Pictures not shown"**: the picture is a separate file, or has a format or address pynb can't load. Paste it into the cell in Jupyter to store it in the notebook.
- **An output says it needs scripts**: pynb never runs scripts from a notebook. For Plotly, Bokeh and similar charts, output a static picture (e.g. PNG) instead.
- **Python still runs in Termux**: tap **Stop Python Kernel** on the home screen.
- **No suggestions**: suggestions need a connected kernel. A kernel started by an older pynb version has no suggestions until you choose **Stop Python Kernel** and connect again.
