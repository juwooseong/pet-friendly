import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import { createPinia, setActivePinia } from 'pinia';
import PlaceReportPage from './PlaceReportPage.vue';

const pushMock = vi.fn();
vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { id: 'place-1' } }),
  useRouter: () => ({ push: pushMock }),
}));
vi.mock('@/api/apiClient', () => ({
  default: { get: vi.fn(), post: vi.fn() },
  extractErrorMessage: (err: any, fallback: string) => err?.response?.data?.error || fallback,
}));
import apiClient from '@/api/apiClient';

function givenPlace(overrides: Record<string, unknown> = {}) {
  (apiClient.get as any).mockResolvedValue({
    data: {
      success: true,
      data: {
        id: 'place-1',
        name: '멍멍 카페',
        category: 'CAFE',
        allowedSizes: ['SMALL'],
        maxWeightLimitKg: 10,
        isIndoorAllowed: false,
        phone: '02-123-4567',
        operatingHours: '10:00-20:00',
        ...overrides,
      },
    },
  });
}

const buttonByText = (wrapper: ReturnType<typeof mount>, text: string) => wrapper.findAll('button').find((b) => b.text() === text)!;

describe('PlaceReportPage (TSK-FE-043)', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    pushMock.mockClear();
    (apiClient.get as any).mockReset();
    (apiClient.post as any).mockReset();
  });

  it('지금 값을 채워 두고, 고친 칸만 보낸 뒤 확인 중 안내를 보여 준다', async () => {
    givenPlace();
    (apiClient.post as any).mockResolvedValue({ data: { success: true } });
    const wrapper = mount(PlaceReportPage);
    await flushPromises();

    expect((wrapper.find('[data-testid="report-max-weight"]').element as HTMLInputElement).value).toBe('10');
    // 중형견 추가, 실내 가능으로
    await wrapper.findAll('label').find((l) => l.text() === '중형견')!.find('input').trigger('change');
    const indoorRow = wrapper.find('[aria-label="실내 동반"]');
    await indoorRow.findAll('button').find((b) => b.text() === '가능')!.trigger('click');
    await wrapper.find('[data-testid="report-description"]').setValue('지난주에 중형견과 실내에 들어갔어요');
    await buttonByText(wrapper, '제보 보내기').trigger('click');
    await flushPromises();

    expect(apiClient.post).toHaveBeenCalledWith('/places/place-1/reports', {
      type: 'POLICY',
      policy: { allowedSizes: ['SMALL', 'MEDIUM'], indoorAllowed: true },
      description: '지난주에 중형견과 실내에 들어갔어요',
    });
    expect(wrapper.find('[data-testid="report-sent"]').text()).toContain('관리자가 확인한 뒤에');
  });

  it('최대 체중을 숫자로 고치면 그 값만 보낸다 (숫자 입력 칸)', async () => {
    givenPlace();
    (apiClient.post as any).mockResolvedValue({ data: { success: true } });
    const wrapper = mount(PlaceReportPage);
    await flushPromises();

    await wrapper.find('[data-testid="report-max-weight"]').setValue('15');
    await buttonByText(wrapper, '제보 보내기').trigger('click');
    await flushPromises();

    expect(apiClient.post).toHaveBeenCalledWith('/places/place-1/reports', {
      type: 'POLICY',
      policy: { maxWeightKg: 15 },
      description: undefined,
    });
  });

  it('바뀐 칸이 없으면 보내지 않고 안내한다', async () => {
    givenPlace();
    const wrapper = mount(PlaceReportPage);
    await flushPromises();

    await buttonByText(wrapper, '제보 보내기').trigger('click');
    await flushPromises();

    expect(apiClient.post).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('달라진 칸을 하나 이상 고쳐 주세요');
  });

  it('전화번호만 고치면 INFO로 전화만 보낸다', async () => {
    givenPlace();
    (apiClient.post as any).mockResolvedValue({ data: { success: true } });
    const wrapper = mount(PlaceReportPage);
    await flushPromises();

    await buttonByText(wrapper, '전화·운영시간').trigger('click');
    await wrapper.find('[data-testid="report-phone"]').setValue('031-111-2222');
    await buttonByText(wrapper, '제보 보내기').trigger('click');
    await flushPromises();

    expect(apiClient.post).toHaveBeenCalledWith('/places/place-1/reports', {
      type: 'INFO',
      info: { phone: '031-111-2222' },
      description: undefined,
    });
  });

  it('동물병원은 동반 조건 제보가 없고, 서버가 거절하면 그 문구를 보여 준다', async () => {
    givenPlace({ category: 'HOSPITAL' });
    (apiClient.post as any).mockRejectedValue({
      response: { status: 409, data: { error: '이 장소에 보내신 제보를 아직 확인하고 있어요.' } },
    });
    const wrapper = mount(PlaceReportPage);
    await flushPromises();

    const types = wrapper.findAll('[aria-label="제보 종류"] button').map((b) => b.text());
    expect(types).toEqual(['전화·운영시간', '폐업·동반 중단']);
    await buttonByText(wrapper, '폐업·동반 중단').trigger('click');
    await buttonByText(wrapper, '제보 보내기').trigger('click');
    await flushPromises();

    expect(apiClient.post).toHaveBeenCalledWith('/places/place-1/reports', { type: 'CLOSED', description: undefined });
    expect(wrapper.text()).toContain('이 장소에 보내신 제보를 아직 확인하고 있어요.');
    expect(wrapper.find('[data-testid="report-sent"]').exists()).toBe(false);
  });
});
