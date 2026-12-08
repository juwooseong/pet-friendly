import { describe, it, expect } from 'vitest';
import { mount } from '@vue/test-utils';
import PlaceImage from './PlaceImage.vue';

describe('PlaceImage', () => {
  it('공식 사진이 있으면 방문자 사진보다 공식 사진을 쓰고 "방문자 사진" 표시가 없다', () => {
    const wrapper = mount(PlaceImage, {
      props: { alt: '장소', imageUrl: 'https://a/official.jpg', reviewImageUrl: '/api/v1/review-images/v.jpg' },
    });

    expect(wrapper.find('img').attributes('src')).toBe('https://a/official.jpg');
    expect(wrapper.text()).not.toContain('방문자 사진');
  });

  it('공식 사진이 없으면 방문자 작은 사진을 "방문자 사진" 표시와 함께 보여 준다 (TSK-FE-036)', () => {
    const wrapper = mount(PlaceImage, {
      props: {
        alt: '장소',
        reviewImageUrl: '/api/v1/review-images/v.jpg',
        reviewThumbnailUrl: '/api/v1/review-images/v_thumb.jpg',
      },
    });

    expect(wrapper.find('[data-testid="place-image-visitor"] img').attributes('src')).toBe(
      '/api/v1/review-images/v_thumb.jpg'
    );
    expect(wrapper.text()).toContain('방문자 사진');
  });

  it('공식 사진이 깨지면 방문자 사진으로, 그것도 깨지면 캐릭터 그림으로 넘어간다', async () => {
    const wrapper = mount(PlaceImage, {
      props: {
        alt: '장소',
        preferThumbnail: false,
        imageUrl: 'https://a/broken.jpg',
        reviewImageUrl: '/api/v1/review-images/v.jpg',
      },
    });

    await wrapper.find('img').trigger('error');
    expect(wrapper.find('[data-testid="place-image-visitor"] img').attributes('src')).toBe('/api/v1/review-images/v.jpg');

    await wrapper.find('img').trigger('error');
    expect(wrapper.find('[data-testid="place-image-placeholder"]').exists()).toBe(true);
    expect(wrapper.text()).not.toContain('방문자 사진');
  });
});
