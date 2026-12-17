import { Image } from 'expo-image';
import { StyleSheet, Text, View } from 'react-native';
import { colors } from '@/theme/colors';

/** 홈 머리글 로고: 민트 핀 + "PetSpot" (웹 BrandLogo와 같은 색) */
export function BrandTitle() {
  return (
    <View style={styles.row} accessible accessibilityRole="header" accessibilityLabel="PetSpot">
      <Image source={require('../../assets/images/logo-pin.png')} style={styles.pin} contentFit="contain" />
      <Text style={styles.text}>
        <Text style={styles.pet}>Pet</Text>
        <Text style={styles.spot}>Spot</Text>
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', gap: 6 },
  pin: { width: 20, height: 25 },
  text: { fontSize: 20, fontWeight: '800', letterSpacing: -0.5 },
  pet: { color: colors.stone800 },
  spot: { color: '#22966d' },
});
