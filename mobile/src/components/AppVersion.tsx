import * as Application from 'expo-application';
import Constants, { ExecutionEnvironment } from 'expo-constants';
import { StyleSheet, Text } from 'react-native';
import { appVersionLabel } from '@/config';
import { colors } from '@/theme/colors';

/** 마이 탭 맨 아래 앱 버전 (TSK-INF-008) — 문의·버그 제보 때 어느 빌드인지 알 수 있게 */
export function AppVersion() {
  const label = appVersionLabel(
    Constants.expoConfig?.version,
    Application.nativeBuildVersion,
    Constants.executionEnvironment === ExecutionEnvironment.StoreClient,
  );
  return <Text style={styles.text}>{label}</Text>;
}

const styles = StyleSheet.create({
  text: { fontSize: 12, color: colors.stone400, textAlign: 'center', marginTop: 4 },
});
