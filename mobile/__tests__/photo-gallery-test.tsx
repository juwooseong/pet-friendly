import { fireEvent, render, screen } from '@testing-library/react-native';
import { PhotoGallery } from '@/components/PhotoGallery';

const images = [
  { uri: 'https://img.example/1.jpg', copyrightType: 'Type1', visitor: false },
  { uri: 'https://img.example/2.jpg', copyrightType: null, visitor: true },
];

describe('<PhotoGallery />', () => {
  test('사진이 없으면 사진 준비 중', async () => {
    await render(<PhotoGallery images={[]} name="멍멍 카페" />);
    expect(screen.getByText('사진 준비 중')).toBeTruthy();
  });

  test('넘기면 번호가 바뀌고 방문자 사진 표시, 누르면 크게 보기와 출처, 닫기', async () => {
    const onIndexChange = jest.fn();
    await render(<PhotoGallery images={images} name="멍멍 카페" caption="한국관광공사" onIndexChange={onIndexChange} />);
    expect(screen.getByText('1 / 2')).toBeTruthy();
    expect(screen.queryByText('방문자 사진')).toBeNull();

    await fireEvent(screen.getByTestId('photo-strip'), 'momentumScrollEnd', {
      nativeEvent: { contentOffset: { x: 750, y: 0 } },
    });
    expect(onIndexChange).toHaveBeenCalledWith(1);
    expect(screen.getByText('2 / 2')).toBeTruthy();
    expect(screen.getByText('방문자 사진')).toBeTruthy();

    await fireEvent.press(screen.getByLabelText('멍멍 카페 사진 2/2, 크게 보기'));
    expect(screen.getByText('방문자 사진 · 한국관광공사')).toBeTruthy();
    await fireEvent.press(screen.getByLabelText('닫기'));
    expect(screen.queryByText('방문자 사진 · 한국관광공사')).toBeNull();
  });

  test('사진을 못 불러오면 그 칸에 안내', async () => {
    await render(<PhotoGallery images={images.slice(0, 1)} name="멍멍 카페" />);
    await fireEvent(screen.getByTestId('photo-0'), 'error', { nativeEvent: { error: 'not found' } });
    expect(screen.getByText('사진을 불러오지 못했어요')).toBeTruthy();
  });
});
