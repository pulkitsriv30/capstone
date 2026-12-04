const fs = require('fs');
const path = require('path');
const { ValidationError } = require('../utils/errors');
const logger = require('../utils/logger');

let multer;
try {
  multer = require('multer');
} catch (_) {
  // Fallback mock when running in dependency-free test environments
  multer = () => ({
    fields: () => (req, res, next) => next(),
    single: () => (req, res, next) => next(),
  });
}

const MAX_FILE_SIZE = 5 * 1024 * 1024; // 5 MB

const ALLOWED_IMAGE_MIMES = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
]);

const ALLOWED_AUDIO_MIMES = new Set([
  'audio/mp4',
  'audio/m4a',
  'audio/mpeg',
  'audio/mp3',
  'audio/wav',
  'audio/x-wav',
  'audio/aac',
  'audio/ogg',
  'audio/webm',
]);

const uploadDir = path.resolve(__dirname, '../../uploads');

const fileFilter = (req, file, cb) => {
  if (file.fieldname === 'image') {
    if (ALLOWED_IMAGE_MIMES.has((file.mimetype || '').toLowerCase())) {
      return cb(null, true);
    }
    return cb(
      new ValidationError(
        `Unsupported image format: ${file.mimetype}. Allowed formats: JPEG, PNG, WebP`
      ),
      false
    );
  }

  if (file.fieldname === 'audio') {
    if (ALLOWED_AUDIO_MIMES.has((file.mimetype || '').toLowerCase())) {
      return cb(null, true);
    }
    return cb(
      new ValidationError(
        `Unsupported audio format: ${file.mimetype}. Allowed formats: MP4, M4A, MPEG, WAV, AAC, WebM`
      ),
      false
    );
  }

  cb(null, true);
};

const multerUpload = multer({
  dest: uploadDir,
  limits: {
    fileSize: MAX_FILE_SIZE,
  },
  fileFilter,
});

const collectUploadedFiles = (req) => {
  const files = [];
  if (req.file) {
    files.push(req.file);
  }
  if (Array.isArray(req.files)) {
    files.push(...req.files);
  } else if (req.files && typeof req.files === 'object') {
    for (const list of Object.values(req.files)) {
      files.push(...list);
    }
  }
  return files;
};

const removeUploadedFiles = (req) => {
  for (const file of collectUploadedFiles(req)) {
    // The AI services delete files they processed; skip anything already gone
    if (!file.path || !fs.existsSync(file.path)) {
      continue;
    }
    try {
      fs.unlinkSync(file.path);
    } catch (err) {
      // The response is already sent, so log instead of throwing
      logger.warn('Failed to delete uploaded file', {
        requestId: req.id,
        path: file.path,
        error: err.message,
      });
    }
  }
};

// Deletes every file multer saved for this request once the response is done,
// whichever path produced it (validation error, thrown error, or success).
const registerUploadCleanup = (req, res) => {
  let cleaned = false;
  const cleanup = () => {
    if (cleaned) return;
    cleaned = true;
    removeUploadedFiles(req);
  };

  res.once('finish', cleanup);
  res.once('close', () => {
    if (res.writableEnded) {
      return cleanup();
    }
    // Client disconnected while the handler is still running (e.g. an AI service
    // is reading the upload). 'finish' will not fire now, so delete the files
    // when the handler ends the response instead of pulling them out from under it.
    const originalEnd = res.end;
    res.end = function (...args) {
      res.end = originalEnd;
      const result = originalEnd.apply(this, args);
      cleanup();
      return result;
    };
  });
};

const withUploadCleanup = (multerMiddleware) => (req, res, next) => {
  registerUploadCleanup(req, res);
  multerMiddleware(req, res, next);
};

const upload = {
  fields: (fields) => withUploadCleanup(multerUpload.fields(fields)),
  single: (name) => withUploadCleanup(multerUpload.single(name)),
};

module.exports = {
  upload,
  MAX_FILE_SIZE,
  ALLOWED_IMAGE_MIMES,
  ALLOWED_AUDIO_MIMES,
};

