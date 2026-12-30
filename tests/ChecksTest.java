import dev.haider.parakh.Checks;

public final class ChecksTest {
    public static void main(String[] args) {
        for (int w : new int[]{720, 1080, 1440, 2436}) {
            for (int h : new int[]{720, 1920, 2340, 3200}) {
                for (int i = 0; i < 98; i++) {
                    float x = (i % 7 + .5f) * w / 7;
                    float y = (i / 7 + .5f) * h / 14;
                    assert Checks.cell(x, y, w, h, 7, 14) == i;
                }
                assert Checks.cell(0, 0, w, h, 7, 14) == 0;
                assert Checks.cell(w - 1, h - 1, w, h, 7, 14) == 97;
                assert Checks.cell(w, 0, w, h, 7, 14) == -1;
                assert Checks.cell(-1, 0, w, h, 7, 14) == -1;
                assert Checks.cell(0, h, w, h, 7, 14) == -1;
            }
        }
        assert Checks.cell(0, 0, 0, 0, 7, 14) == -1;
        assert Checks.buttons(true, true).isEmpty();
        assert Checks.buttons(true, false).contains("down");
        assert Checks.buttons(false, true).contains("up");
        assert Checks.buttons(false, false).contains("Neither");
        assert Checks.percent(1, 3) == 33;
        assert Checks.percent(3, 3) == 100;
        assert Checks.percent(0, 100) == 0;
        assert Checks.percent(-1, 100) == -1;
        assert Checks.percent(1, 0) == -1;
        assert Checks.percent(110, 100) == -1;
        for (int i = -1; i <= 8; i++) assert Checks.batteryWarning(i).isEmpty() == (i == 2);
        assert Checks.buildWarning("release-keys", "user").isEmpty();
        assert !Checks.buildWarning("test-keys", "user").isEmpty();
        assert !Checks.buildWarning("release-keys", "userdebug").isEmpty();
        assert !Checks.buildWarning(null, null).isEmpty();
        assert !Checks.buildWarning("dev-keys", "eng").isEmpty();
        System.out.println("Passed touch grid, volume key, battery and build signal tests.");
    }
}
