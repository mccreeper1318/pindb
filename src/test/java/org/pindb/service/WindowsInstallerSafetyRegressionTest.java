package org.pindb.service;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WindowsInstallerSafetyRegressionTest {
    private static final String WINDOWS_UPGRADE_UUID = "333e60e6-ca34-4411-9fce-6b1d6c8ff2c9";

    @Test
    void windowsInstallerUsesDedicatedPerUserApplicationDirectory() throws Exception {
        String build = Files.readString(Path.of("build.gradle"));
        String packageCommand = build.lines()
                .filter(line -> line.contains("commandLine 'jpackage'") && line.contains("'--type', 'exe'"))
                .findFirst()
                .orElseThrow();

        assertTrue(packageCommand.contains("'--icon', windowsIconFile.get().asFile.absolutePath"));
        assertTrue(build.contains("def associations = windowsAssociationsFile.get().asFile"));
        assertTrue(packageCommand.contains("'--win-per-user-install'"));
        assertTrue(packageCommand.contains("'--install-dir', 'PinDB-App'"));
        assertFalse(packageCommand.contains("'--win-dir-chooser'"));
        assertTrue(packageCommand.contains("'--win-upgrade-uuid', windowsUpgradeUuid"));
        assertTrue(packageCommand.contains("'--resource-dir', file('packaging/windows').absolutePath"));
        String overrides = Files.readString(Path.of("packaging/windows/overrides.wxi"));
        assertTrue(overrides.contains("<?undef JpAllowDowngrades ?>"));
        assertTrue(build.contains("def windowsUpgradeUuid = '" + WINDOWS_UPGRADE_UUID + "'"));
    }

    @Test
    void windowsCiBuildsTheInstallerSoSafetyConfigurationCannotRot() throws Exception {
        String workflow = normalizedWorkflow(".github/workflows/windows-ci.yml");

        assertTrue(workflow.contains("Install WiX"));
        assertTrue(workflow.contains("check packageWindows"));
        assertTrue(workflow.contains("CI_APP_VERSION"));
        assertTrue(workflow.contains("CI_NATIVE_VERSION"));
        assertTrue(workflow.contains("Upload verified installer ${{ inputs.app_version }}"));
        assertTrue(workflow.contains("Expected exactly one Windows EXE installer"));
        assertTrue(workflow.contains("Smoke-test Windows installer safety"));
        assertTrue(workflow.contains("windows-installer-safety-smoke.ps1"));
    }

    @Test
    void safetySmokeTestUsesTheSameIsolatedDirectoryAndUpgradeLineage() throws Exception {
        String script = Files.readString(Path.of("scripts/windows-installer-safety-smoke.ps1"));

        assertTrue(script.contains("$upgradeUuid = \"" + WINDOWS_UPGRADE_UUID + "\""));
        assertTrue(script.contains("$installDirectory = \"PinDB-App\""));
        assertTrue(script.contains("A failed upgrade attempt removed the existing PinDB installation."));
        assertTrue(script.contains("Documents sentinel was removed."));
        assertTrue(script.contains("\"--resource-dir\", $resourcesPath"));
        assertTrue(script.contains("Get-NativeVersion \"0.5.0-beta.3\""));
        assertTrue(script.contains("writeNativeInstallerSmokeVersions"));
        assertTrue(script.contains("native-installer-smoke-versions.txt"));
        assertTrue(script.contains("Build-TestMsi -Version $native"));
        assertTrue(script.contains("$previousMsi, \"/qn\", \"/norestart\") -ExpectFailure"));
        assertTrue(script.contains("Installer modified user-data fixture"));
    }

    @Test
    void updateDocumentationSeparatesApplicationFilesFromUserData() throws Exception {
        String documentation = Files.readString(Path.of("docs/update-system.md"));

        assertTrue(documentation.contains("%LOCALAPPDATA%\\PinDB-App"));
        assertTrue(documentation.contains("%LOCALAPPDATA%\\PinDB"));
        assertTrue(documentation.contains("Do not run a legacy uninstaller against a directory that also contains user files."));
    }

    private static String normalizedWorkflow(String path) throws Exception {
        return Files.readString(Path.of(path)).replace("\r\n", "\n").replace('\r', '\n');
    }
}
