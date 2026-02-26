# -*- mode: python ; coding: utf-8 -*-
# Lean spec for pqsteg_receiver — excludes heavy Anaconda packages not used by receiver.py

EXCLUDES = [
    'pandas', 'matplotlib', 'sklearn', 'scipy', 'IPython', 'jupyter',
    'notebook', 'jupyterlab', 'bokeh', 'sqlalchemy', 'boto3', 'botocore',
    'astropy', 'pyarrow', 'openpyxl', 'lxml', 'h5py', 'tables', 'numba',
    'llvmlite', 'zmq', 'PyQt5', 'tkinter', '_tkinter', 'tornado',
    'distributed', 'dask', 'xarray', 'statsmodels', 'sympy', 'altair',
    'plotly', 'panel', 'pyviz_comms', 'holoviews', 'hvplot', 'param',
    'fsspec', 'pyarrow', 'jinja2', 'sphinx', 'docutils', 'babel',
    'black', 'isort', 'pylint', 'jedi', 'parso', 'pygments',
    'nbformat', 'nbconvert', 'nbclient', 'traitlets', 'ipykernel',
    'pytest', 'pkg_resources._vendor', 'setuptools', 'pip',
    'psutil', 'win32com', 'pywintypes',
]

block_cipher = None

a = Analysis(
    ['receiver.py'],
    pathex=['.'],
    binaries=[],
    datas=[],
    hiddenimports=['kyber', 'Crypto', 'cryptography', 'cv2', 'numpy', 'skimage'],
    hookspath=[],
    excludes=EXCLUDES,
    win_no_prefer_redirects=False,
    win_private_assemblies=False,
    cipher=block_cipher,
    noarchive=False,
)

pyz = PYZ(a.pure, a.zipped_data, cipher=block_cipher)

exe = EXE(
    pyz,
    a.scripts,
    a.binaries,
    a.zipfiles,
    a.datas,
    [],
    name='pqsteg_receiver',
    debug=False,
    bootloader_ignore_signals=False,
    strip=False,
    upx=True,
    upx_exclude=[],
    runtime_tmpdir=None,
    console=True,
    disable_windowed_traceback=False,
    target_arch=None,
    codesign_identity=None,
    entitlements_file=None,
)
