# UltraShot AI Enhance — Backend Service

Secure, zero-retention cloud backend for UltraShot AI Enhance Android application.

## Features
- **Real AI Models**: Integrates with pretrained **CodeFormer** (face restoration, deblurring, denoising) and **Real-ESRGAN** (generative super-resolution up to 4K).
- **Zero Retention**: Uploaded images are stored ephemerally in temp storage only for the duration of the API call, and deleted in `finally` blocks upon completion.
- **Aspect-Ratio Preservation**: Intelligently computes landscape (3840 x H) or portrait (W x 3840) dimensions preserving original sensor ratio.
- **Security**: Provider API tokens (`REPLICATE_API_TOKEN`) remain securely on the server and are never packaged into client APKs.

## Environment Variables
- `PORT`: HTTP port (default `8080`)
- `REPLICATE_API_TOKEN`: Optional Replicate token for cloud CodeFormer & Real-ESRGAN execution.
- `MAX_FILE_SIZE_MB`: Max upload size limit in MB (default `15`).

## Running Locally / Development
```bash
cd backend
npm install
npm run dev
```

## Deploying to Google Cloud Run
```bash
gcloud builds submit --tag gcr.io/PROJECT_ID/ultrashot-ai-backend
gcloud run deploy ultrashot-ai-backend \
  --image gcr.io/PROJECT_ID/ultrashot-ai-backend \
  --platform managed \
  --allow-unauthenticated \
  --set-env-vars REPLICATE_API_TOKEN=your_token_here
```
Once deployed, set the Cloud Run URL in the Android app's **Backend Settings** dialog!
