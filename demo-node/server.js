/**
 * TeamCity Node Demo —— 对齐参考视频的第二个项目：
 * express + cors + morgan，GET /user 返回 JSON，监听 3000。
 */
import express from 'express';
import cors from 'cors';
import morgan from 'morgan';

const app = express();

app.use(cors());
app.use(morgan('dev'));

app.get('/user', (_req, res) => {
  res.status(200).json({
    code: 1,
    data: 'userres',
  });
});

app.listen(3000, () => {
  console.log('Server is running on port 3000');
});
