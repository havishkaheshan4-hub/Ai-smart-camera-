import express, { Request, Response } from 'express';
import multer from 'multer';
import cors from 'cors';
import path from 'path';
import fs from 'fs';
import dotenv from 'dotenv';
import { processImageEnhancement } from './enhancer';
import { EnhancementRequestOptions } from './types';

dotenv.config();

const app = express();
const PORT = process.env.PORT || 8080;
const MAX_FILE_SIZE_MB = parseInt(process.env.MAX_FILE_SIZE_MB || '15', 10);

// Ensure temp uploads folder exists
const uploadsDir = path.join(__dirname, '..', 'temp_uploads');
if (!fs.existsSync(uploadsDir)) {
  fs.mkdirSync(uploadsDir, { recursive: true });
}

// Multer storage for temporary processing
const storage = multer.diskStorage({
  destination: (_req, _file, cb) => {
    cb(null, uploadsDir);
  },
  filename: (_req, file, cb) => {
    const uniqueSuffix = Date.now() + '-' + Math.round(Math.random() * 1e9);
    cb(null, 'input-' + uniqueSuffix + path.extname(file.originalname || '.jpg'));
  }
});

const upload = multer({
  storage,
  limits: {
    fileSize: MAX_FILE_SIZE_MB * 1024 * 1024
  },
  fileFilter: (_req, file, cb) => {
    const allowedMime = ['image/jpeg', 'image/png', 'image/webp', 'image/heic'];
    if (allowedMime.includes(file.mimetype.toLowerCase())) {
      cb(null, true);
    } else {
      cb(new Error(`Unsupported file type: ${file.mimetype}. Allowed: JPEG, PNG, WEBP.`));
    }
  }
});

app.use(cors());
app.use(express.json());

// 1. Health check endpoint
app.get('/api/health', (_req: Request, res: Response) => {
  res.json({
    status: 'healthy',
    service: 'UltraShot AI Enhancement Backend',
    uptime: process.uptime(),
    timestamp: new Date().toISOString()
  });
});

// 2. Info & Disclosure endpoint
app.get('/api/info', (_req: Request, res: Response) => {
  res.json({
    name: 'UltraShot AI Enhance Engine',
    version: '1.0.0',
    capabilities: {
      denoise: true,
      deblur: true,
      faceRestoration: true,
      superResolution4k: true,
      naturalColorCorrection: true
    },
    privacyAndRetention: {
      zeroRetention: true,
      description: 'Photos sent to UltraShot AI backend are held only ephemerally in RAM or temporary storage during inference. Temporary server files are permanently deleted immediately upon response completion.',
      disclaimer: 'AI Super-Resolution synthesizes realistic high-frequency detail based on neural priors. Output dimensions are clearly indicated.'
    },
    maxUploadSizeMb: MAX_FILE_SIZE_MB
  });
});

// 3. Image Enhancement Endpoint
app.post('/api/enhance', upload.single('image'), async (req: Request, res: Response) => {
  if (!req.file) {
    res.status(400).json({ error: 'No image file uploaded. Expected field name: "image"' });
    return;
  }

  const tempFilePath = req.file.path;

  try {
    const options: EnhancementRequestOptions = {
      mode: (req.body.mode as any) || 'auto',
      upscale4k: req.body.upscale_4k === 'true' || req.body.upscale_4k === true,
      faceRestore: req.body.face_restore === 'true' || req.body.face_restore === true,
      fidelity: parseFloat(req.body.fidelity || '0.7'),
      denoiseLevel: parseInt(req.body.denoise_level || '50', 10)
    };

    console.log(`[Backend] Received image: ${req.file.originalname} (${req.file.size} bytes). Processing...`);

    const result = await processImageEnhancement(tempFilePath, options);

    // Set metadata headers
    res.setHeader('Content-Type', result.contentType);
    res.setHeader('X-Original-Width', result.originalWidth.toString());
    res.setHeader('X-Original-Height', result.originalHeight.toString());
    res.setHeader('X-Output-Width', result.outputWidth.toString());
    res.setHeader('X-Output-Height', result.outputHeight.toString());
    res.setHeader('X-Is-4K', result.is4k ? 'true' : 'false');
    res.setHeader('X-Provider-Used', result.providerUsed);
    res.setHeader('X-Processing-Time-Ms', result.processingTimeMs.toString());

    // Send binary image
    res.send(result.imageBuffer);
  } catch (error: any) {
    console.error('[Backend] Enhancement error:', error);
    res.status(500).json({
      error: 'Enhancement failed',
      message: error.message || 'Internal server error during AI image processing'
    });
  } finally {
    // Zero-retention: Ephemeral temporary file deletion
    try {
      if (fs.existsSync(tempFilePath)) {
        fs.unlinkSync(tempFilePath);
        console.log(`[Backend] Deleted temporary file: ${tempFilePath}`);
      }
    } catch (cleanupErr) {
      console.warn(`[Backend] Failed to delete temp file ${tempFilePath}:`, cleanupErr);
    }
  }
});

app.listen(PORT, () => {
  console.log(`UltraShot AI Backend listening on port ${PORT}`);
});
