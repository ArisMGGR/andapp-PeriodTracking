// Expo config plugin: makes the Android native build use a newer CMake.
//
// The default CMake 3.22.1 ships a ninja that cannot handle Windows paths over
// 260 characters, and React Native's native modules produce such paths when the
// project folder is not near the drive root. CMake 3.31 handles long paths
// (Windows long-path support must be enabled, which it is on most PCs).
//
// Install it once in Android Studio: SDK Manager > SDK Tools > CMake 3.31.6
// (Android Studio also offers to install it when it opens the project).
const { withAppBuildGradle } = require('expo/config-plugins');

const CMAKE_VERSION = '3.31.6';
const MARKER = '// withCmakeVersion';

module.exports = function withCmakeVersion(config) {
  return withAppBuildGradle(config, (cfg) => {
    if (!cfg.modResults.contents.includes(MARKER)) {
      cfg.modResults.contents += `
${MARKER}
android {
    externalNativeBuild {
        cmake {
            version "${CMAKE_VERSION}"
        }
    }
}
`;
    }
    return cfg;
  });
};
