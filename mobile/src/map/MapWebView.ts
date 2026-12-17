import type { ComponentType, Ref } from 'react';
import { WebView, type WebViewProps } from 'react-native-webview';

/**
 * react-native-webview 14.0.1 타입은 `class WebView<P = undefined> extends Component<WebViewProps & P>`라
 * TypeScript 6에서 `WebViewProps & undefined`가 never가 되어 어떤 속성도 넘길 수 없다 (실행에는 문제 없음).
 * 타입만 바로잡아 쓴다 - 라이브러리 타입이 고쳐지면 WebView를 바로 쓴다.
 */
export type MapWebViewHandle = Pick<WebView<object>, 'injectJavaScript' | 'reload'>;

export const MapWebView = WebView as unknown as ComponentType<WebViewProps & { ref?: Ref<MapWebViewHandle> }>;
