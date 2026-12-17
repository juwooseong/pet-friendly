import Ionicons from '@expo/vector-icons/Ionicons';
import { Tabs } from 'expo-router';
import type { ComponentProps } from 'react';
import type { ColorValue } from 'react-native';
import { BrandTitle } from '@/components/BrandTitle';
import { colors } from '@/theme/colors';

type IconName = ComponentProps<typeof Ionicons>['name'];

function tabIcon(name: IconName, focusedName: IconName) {
  return function TabBarIcon({ color, focused, size }: { color: ColorValue; focused: boolean; size: number }) {
    return <Ionicons name={focused ? focusedName : name} color={color as string} size={size} />;
  };
}

/** 아래 탭 4개: 웹 휴대폰 화면의 아래 탭과 같은 순서 (즐겨찾기는 마이 안으로) */
export default function TabLayout() {
  return (
    <Tabs
      screenOptions={{
        tabBarActiveTintColor: colors.amber500,
        tabBarInactiveTintColor: colors.stone500,
        headerTitleStyle: { fontWeight: '800', color: colors.stone800 },
        sceneStyle: { backgroundColor: colors.cream50 },
      }}
    >
      <Tabs.Screen name="index" options={{ title: '홈', headerTitle: () => <BrandTitle />, tabBarIcon: tabIcon('home-outline', 'home') }} />
      <Tabs.Screen name="search" options={{ title: '탐색', tabBarIcon: tabIcon('search-outline', 'search') }} />
      <Tabs.Screen name="map" options={{ title: '지도', tabBarIcon: tabIcon('map-outline', 'map') }} />
      <Tabs.Screen name="my" options={{ title: '마이', tabBarIcon: tabIcon('person-outline', 'person') }} />
    </Tabs>
  );
}
