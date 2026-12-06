/*
 * Copyright (C) 2014, The OpenURP Software.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.xurp.qos.evaluation.web.ws

import org.beangle.commons.activation.MediaTypes
import org.beangle.transfer.exporter.ExcelWriter
import org.beangle.webmvc.view.{Stream, View}

import java.io.{ByteArrayInputStream, ByteArrayOutputStream}

/** Excel 导出：WS 内直接输出 xlsx 流，供旧 FTL 的导出按钮迁移使用。 */
trait ExcelExportSupport {

  protected def excelView(fileName: String, caption: String, titles: Seq[Any],
                          rows: Iterable[Seq[Any]]): View = {
    val out = new ByteArrayOutputStream()
    val writer = new ExcelWriter(out)
    try {
      writer.writeHeader(Some(caption), titles.map(_.toString).toArray)
      rows.foreach(row => writer.write(row))
    } finally {
      writer.close()
    }
    val bytes = out.toByteArray
    Stream(new ByteArrayInputStream(bytes),
      MediaTypes.as("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
      fileName, Some(bytes.length.toLong))
  }

  protected def emptyExcel(fileName: String): View = {
    Stream(new ByteArrayInputStream(Array.emptyByteArray),
      MediaTypes.as("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
      fileName, Some(0L))
  }
}
