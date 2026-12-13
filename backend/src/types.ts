export interface EnhancementRequestOptions {
  mode: 'auto' | 'portrait' | 'landscape' | 'low_light';
  upscale4k: boolean;
  faceRestore: boolean;
  fidelity: number; // 0.0 to 1.0 (CodeFormer fidelity)
  denoiseLevel: number; // 0 to 100
}

export interface EnhancementResult {
  imageBuffer: Buffer;
  contentType: string;
  originalWidth: number;
  originalHeight: number;
  outputWidth: number;
  outputHeight: number;
  is4k: boolean;
  providerUsed: string;
  processingTimeMs: number;
}
