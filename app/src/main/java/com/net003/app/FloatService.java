    private void toggle() {
        if (CutVpnService.active) {
            CutVpnService.restoreNow();
        } else {
            startService(new Intent(this, CutVpnService.class));
        }
    }
