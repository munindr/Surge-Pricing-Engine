# Task 3 - Submission Checklist

Everything in `mindmatrix` is built, tested and committed locally. One item cannot be completed
without your GitHub account: **creating the public GitHub repository**. Follow the steps below in
order, and replace the placeholder link before uploading.

Current placeholder used in `README.md` and the report PDF:

```
[ADD PUBLIC GITHUB REPOSITORY LINK]
```

---

## 1. Publish the public GitHub repository

The project is already a local git repository on branch `main` with all source, tests, docs,
screenshots and the sample transcripts committed.

**Option A - GitHub website**

1. Sign in to GitHub and create a new **Public** repository, for example
   `mindmatrix-task3-surge-pricing`. Do **not** tick "Add a README", ".gitignore" or a license
   (the local repository already has them).
2. In a terminal, run:

   ```bat
   cd "C:\Users\Manoj Reddy\OneDrive\Desktop\mindmatrix"
   git remote add origin https://github.com/<your-username>/mindmatrix-task3-surge-pricing.git
   git push -u origin main
   ```

**Option B - GitHub CLI** (install `gh` and run `gh auth login` first)

```bat
cd "C:\Users\Manoj Reddy\OneDrive\Desktop\mindmatrix"
gh repo create mindmatrix-task3-surge-pricing --public --source . --remote origin --push
```

Copy the resulting public URL, for example
`https://github.com/<your-username>/mindmatrix-task3-surge-pricing`.

---

## 2. Put the public link in the README and the report

1. Open `README.md`. In the **Deliverables** table (and the note directly below it), replace the
   "Not published yet" text with the public URL.
2. Open `docs/report/build_report.py`. Replace the line

   ```python
   GITHUB_LINK = "[ADD PUBLIC GITHUB REPOSITORY LINK]"
   ```

   with your URL, for example `GITHUB_LINK = "https://github.com/<your-username>/mindmatrix-task3-surge-pricing"`.
3. Rebuild the report PDF (this also refreshes the three screenshots):

   ```bat
   pip install pillow reportlab
   python docs\report\build_report.py
   ```

   Check that `docs\report\Task3_Report.pdf` is still 3 pages and that the link is no longer shown in red.
4. Commit and push the update:

   ```bat
   git add README.md docs/report/build_report.py docs/report/Task3_Report.pdf
   git commit -m "Add public GitHub repository link to README and report"
   git push
   ```

---

## 3. Rebuild the source ZIP for the portal

The archive in `dist\mindmatrix-task3-surge-pricing.zip` currently contains the project with the
placeholder link. After step 2, regenerate it so the ZIP matches the public repository:

```powershell
cd "C:\Users\Manoj Reddy\OneDrive\Desktop\mindmatrix"
Remove-Item dist\mindmatrix-task3-surge-pricing.zip -ErrorAction SilentlyContinue
$stage = Join-Path $env:TEMP "mindmatrix-task3-surge-pricing"
if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
New-Item -ItemType Directory $stage | Out-Null
Copy-Item README.md, build.bat, run.bat, test.bat, demo.bat, .gitignore $stage
Copy-Item -Recurse src, test, docs $stage
Compress-Archive -Path $stage -DestinationPath dist\mindmatrix-task3-surge-pricing.zip
```

The ZIP deliberately excludes compiled `out\`/`out-test\` folders, `dist\` itself and `.git\`.

---

## 4. Final verification before uploading

Run these from the project folder:

| Check | Command | Expected |
|---|---|---|
| Build | `build.bat` | `Build successful. Classes written to out\` |
| Tests | `test.bat` | `Checks run : 335`, `Checks failed: 0`, `RESULT: ALL TESTS PASSED` |
| Demo | `demo.bat` | Contains `DEMO SUMMARY - 8 requests: 6 assigned (active), 1 rejected, 1 cancelled`, then `Goodbye. Drive safe!` |
| Interactive | `run.bat` | Menu appears; option `0` exits |
| Report | open `docs\report\Task3_Report.pdf` | 3 pages, screenshots visible, public GitHub URL shown |
| Repository | `git status` | `nothing to commit, working tree clean` |

---

## 5. Portal upload (your side)

Upload the following to the MindMatrix portal as required by the brief:

- **Source ZIP:** `dist\mindmatrix-task3-surge-pricing.zip`
- **Public GitHub repository link:** the URL from step 1 (not the placeholder)
- **Project report PDF:** `docs\report\Task3_Report.pdf`

The report contains the overview and approach, features, major working logic, real console
screenshots and the public GitHub repository link. The portal itself is not accessible from this
environment, so the upload has to be done manually.
